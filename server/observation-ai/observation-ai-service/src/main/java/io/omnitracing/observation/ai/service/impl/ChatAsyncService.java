package io.omnitracing.observation.ai.service.impl;

import io.omnitracing.common.util.JsonUtils;
import io.omnitracing.observation.ai.config.DiagnosisAppConfig;
import io.omnitracing.observation.ai.dto.chat.AiMessageRecordExtDTO;
import io.omnitracing.observation.ai.dto.chat.SaveMessageRequestDTO;
import io.omnitracing.observation.ai.dto.chat.KnotSseEventObj;
import io.omnitracing.observation.ai.entity.AiIncidentAnalysisRecord;
import io.omnitracing.observation.ai.entity.AiMessageRecord;
import io.omnitracing.observation.ai.entity.DiagnosisConversationPO;
import io.omnitracing.observation.ai.enums.*;
import io.omnitracing.observation.ai.facade.enums.ConversationType;
import io.omnitracing.observation.ai.service.*;
import io.omnitracing.observation.ai.service.diagnosis.client.*;

import io.omnitracing.observation.ai.service.diagnosis.client.factory.AgentStreamHandlerFactory;
import io.omnitracing.observation.ai.utils.AssertUtils;
import io.omnitracing.observation.ai.vo.req.ChatRequestVO;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletResponse;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;

/**
 * 聊天异步处理服务
 * 将 @Async 方法从 Controller 抽到独立 Service，确保 Spring AOP 代理生效
 *
 * @date 2026/6/30
 */
@Slf4j
@Service
public class ChatAsyncService {

    private static final String MESSAGE_SAVED_EVENT_NAME = "MESSAGE_SAVED";

    @Resource
    private SseService sseService;

    @Resource
    private AiMessageRecordService messageRecordService;

    @Resource
    private DiagnosisAgentClient diagnosisAgentClient;

    @Resource
    private DiagnosisAppConfig config;

    @Resource
    private Executor aiTaskExecutor;

    @Resource
    private RedisStreamPublisher redisStreamPublisher;

    @Resource
    private IncidentAnalysisAsyncService incidentAnalysisAsyncService;

    @Resource
    private AiIncidentAnalysisRecordService aiIncidentAnalysisRecordService;

    @Resource
    private DiagnosisConversationService diagnosisConversationService;

    @Resource
    private PromptBuilder promptBuilder;

    @Resource
    private AgentStreamHandlerFactory agentStreamHandlerFactory;

    /**
     * 异步对话knot智能体
     * 注意：SseEmitter 由 Controller 同步创建并返回，本方法仅负责后台流式处理
     * 并通过 sseService.sendToSession 推送数据到已建立的连接
     */
    public SseEmitter processAiReplyAsync(ChatRequestVO request, HttpServletResponse response) {
        ChatTypeEnum chatType = ChatTypeEnum.getByCode(request.getMsgType());
        AssertUtils.notNull(chatType, "chatType不能为空");
        AssertUtils.isTrue(ChatTypeEnum.NORMAL_CHAT.equals(chatType) || ChatTypeEnum.ATTACH_STREAM.equals(chatType),
                "不支持的chatType:" + chatType.getCode());

        ConversationIdentity identity = this.resolveConversationIdentity(request.getSessionId());
        SseEmitter emitter = sseService.createEmitter(identity.aiConversationId, response);
        saveUserMessage(request, identity.aiConversationId);

        aiTaskExecutor.execute(() -> doProcessAiReply(request, chatType, identity));
        return emitter;
    }

    /**
     * 解析对话身份，确定 aiConversationId 和背景知识。
     */
    private ConversationIdentity resolveConversationIdentity(Long sessionId) {
        AiMessageRecord latest = messageRecordService.queryLastestMessage(sessionId);
        if (latest == null || StringUtils.isBlank(latest.getExt())) {
            //之前没有对话记录，新建conversation
            return new ConversationIdentity(UUID.randomUUID().toString(), StringUtils.EMPTY, true);
        }

        AiMessageRecordExtDTO ext = JsonUtils.toObject(latest.getExt(), AiMessageRecordExtDTO.class);
        DiagnosisConversationPO conv = diagnosisConversationService.getLatestConversation(ext.getAiConversationId());
        if (conv == null) {
            //异常数据，不影响主流程
            return new ConversationIdentity(UUID.randomUUID().toString(), StringUtils.EMPTY, true);
        }

        if (ConversationType.PERSONAL.getCode().equals(conv.getConversationType())) {
            return new ConversationIdentity(conv.getAiConversationId(), StringUtils.EMPTY, false);
        }

        // 团队账号：生成新 aiConversationId，上次内容作为背景知识
        return new ConversationIdentity(UUID.randomUUID().toString(), promptBuilder.buildBackgroundKnowledgePrompt(latest.getContent()), true);
    }

    /**
     * 保存用户消息记录。
     */
    private void saveUserMessage(ChatRequestVO request, String aiConversationId) {
        SaveMessageRequestDTO dto = SaveMessageRequestDTO.builder()
                .senderType(SenderTypeEnum.USER.getCode())
                .sender(request.getSender())
                .aiMessageRecordExtDTO(AiMessageRecordExtDTO.builder().aiConversationId(aiConversationId).build())
                .sessionId(request.getSessionId())
                .content(request.getContent())
                .build();
        messageRecordService.createMessage(dto);
    }

    /**
     * 异步执行 AI 回复处理。
     */
    private void doProcessAiReply(ChatRequestVO request, ChatTypeEnum chatType, ConversationIdentity identity) {
        try {
            log.info("processAiReplyAsync start, chatType:{}, aiConversationId:{}", chatType, identity.aiConversationId);
            if (ChatTypeEnum.NORMAL_CHAT.equals(chatType)) {
                this.handleNormalChat(request, identity);
            } else {
                this.attachStream(request, identity.aiConversationId);
            }
        } catch (Exception e) {
            log.error("processKnotReplyAsync error:", e);
            sseService.complete(identity.aiConversationId);
        }
    }

    /**
     * 处理普通对话：获取并发许可后创建新对话。
     */
    private void handleNormalChat(ChatRequestVO request, ConversationIdentity identity) {
        this.createNewChat(identity.aiConversationId, request, identity.backgroundKnowledge, identity.newSession);
    }

    /**
     * 对接已存在的流内容
     *
     * @param request
     * @param clientSessionId
     */
    private void attachStream(ChatRequestVO request, String clientSessionId) throws InterruptedException {
        try {
            AssertUtils.notNull(request.getExt(), "ext不能为空");
            AssertUtils.notNull(request.getExt().getIncidentId(), "ext内部incidentId不能为空");

            String incidentId = request.getExt().getIncidentId();
            AiIncidentAnalysisRecord aiIncidentAnalysisRecord = aiIncidentAnalysisRecordService.getByIncidentId(incidentId);
            String runningAiConversationId = aiIncidentAnalysisRecord.getAiConversationId();
            AssertUtils.notNull(runningAiConversationId, "runningAiConversationId参数异常");

            AttachStreamResult streamResult = this.extractStreamToMsg(runningAiConversationId, clientSessionId);
            AiMessageRecord record = this.saveAiAnswerRecord(streamResult.getContent(), request.getSessionId(), runningAiConversationId);
            this.sendMessageSavedEvent(clientSessionId, record);

            // RUN_FINISHED 必须是最后一个 AG-UI 业务事件，避免前端结束消费后遗漏 messageId
            if (StringUtils.isNotBlank(streamResult.getRunFinishedEventData())) {
                sseService.sendToSession(clientSessionId, StreamEventType.RUN_FINISHED.name(),
                        streamResult.getRunFinishedEventData());
            }
        }finally {
            sseService.complete(clientSessionId);
        }
    }


    /**
     * 提取sse流的内容
     *
     * @param runningAiConversationId
     * @param clientSessionId
     * @return
     * @throws InterruptedException
     */
    private AttachStreamResult extractStreamToMsg(String runningAiConversationId,String clientSessionId) throws InterruptedException {

        int nullTimes = 0;
        int maxWaitTimes = 10;
        long startAttachTimeMillis = System.currentTimeMillis();
        StringBuffer textStb = new StringBuffer();
        String runFinishedEventData = null;

        while (true) {

            String sseContent = redisStreamPublisher.blockPoll(runningAiConversationId, 5);
            if (sseContent == null) {
                nullTimes++;
                log.info("nullTimes:{},runningAiConversationId:{}", nullTimes, runningAiConversationId);
                TimeUnit.MILLISECONDS.sleep(1000);
                continue;
            }

            //如果连续超过指定轮次都获取不到数据，则退出循环
            if (nullTimes >= maxWaitTimes) {
                log.warn("attachStream end，nullTimes:{}", nullTimes);
                break;
            }

            //如果超过10分钟，则退出循环
            if (System.currentTimeMillis() - startAttachTimeMillis > 60 * 1000 * 10) {
                log.warn("attachStream end，timeout");
                break;
            }

            if (AnalysisStatusEnum.DONE.getCode().equals(sseContent) ||
                    AnalysisStatusEnum.FAILED.getCode().equals(sseContent)) {
                log.info("attachStream end");
                break;
            }

            KnotSseEventObj knotSseEventObj = JsonUtils.toObject(sseContent, KnotSseEventObj.class);
            if (knotSseEventObj == null) {
                nullTimes++;
                continue;
            }

            if (StreamEventType.TEXT_MESSAGE_CONTENT.name().equals(knotSseEventObj.getType())) {
                textStb.append(knotSseEventObj.getDelta());
            }

            if (StreamEventType.RUN_FINISHED.name().equals(knotSseEventObj.getType())) {
                // 延迟到本地消息落库并发送 MESSAGE_SAVED 后再推送，保持终止事件语义
                runFinishedEventData = sseContent;
            } else {
                sseService.sendToSession(clientSessionId, knotSseEventObj.getType(), sseContent);
            }
            nullTimes = 0;
        }

        return new AttachStreamResult(textStb.toString(), runFinishedEventData);
    }

    /**
     * 创建新的对话
     *
     * @param aiConversationId
     * @param request
     */
    private void createNewChat(String aiConversationId, ChatRequestVO request, String backgroundKnowledge, boolean newSession) {
        ChatExtra chatExtra = new ChatExtra();
        chatExtra.setBackgroundKnowledge(backgroundKnowledge);
        if (request.getExt() != null && request.getExt().getPageContext() != null) {
            chatExtra.setPageContext(request.getExt().getPageContext());
        }
        ConversationContext ctx = ConversationContext.builder()
                .conversationId(aiConversationId)
                .agentId(config.getUserChatAgentId())
                .model(config.getAgentDefaultModel())
                .chatUser(request.getSender())
                //注入上下文信息
                .chatExtra(chatExtra)
                .newSession(newSession)
                .build();
        AgentStreamHandler userChatAgentStreamHandler = agentStreamHandlerFactory.createUserChatAgentStreamHandler(ctx,
                request.getSessionId());
        diagnosisAgentClient.chat(ctx, request.getContent(), userChatAgentStreamHandler);
    }



    /**
     * 通过 AG-UI CUSTOM 事件发送已落库消息的本地标识。
     */
    private void sendMessageSavedEvent(String sseSessionId, AiMessageRecord record) {
        if (record == null || StringUtils.isBlank(record.getMessageId())) {
            return;
        }

        Map<String, Object> value = new LinkedHashMap<>();
        value.put("messageId", record.getMessageId());
        value.put("sessionId", record.getSessionId());

        Map<String, Object> customEvent = new LinkedHashMap<>();
        customEvent.put("type", StreamEventType.CUSTOM.name());
        customEvent.put("name", MESSAGE_SAVED_EVENT_NAME);
        customEvent.put("value", value);

        sseService.sendToSession(sseSessionId, StreamEventType.CUSTOM.name(),
                JsonUtils.toString(customEvent));
    }


    /**
     * 发送AI答案消息
     *
     * @param content
     * @param sessionId
     * @return 保存后的消息记录(含 messageId);content 为空或 sessionId 为空时返回 null
     */
    private AiMessageRecord saveAiAnswerRecord(String content, Long sessionId, String aiConversationId) {
        if (StringUtils.isBlank(content) || sessionId == null) {
            return null;
        }
        log.info("对话:{},共累计:{}个字符", sessionId, content.length());
        SaveMessageRequestDTO saveMessageRequestDTO = SaveMessageRequestDTO.builder()
                .senderType(SenderTypeEnum.AI.getCode())
                .sender("Knot")
                .sessionId(sessionId)
                .aiMessageRecordExtDTO(AiMessageRecordExtDTO.builder().aiConversationId(aiConversationId).build())
                .content(content)
                .build();
        return messageRecordService.createMessage(saveMessageRequestDTO);
    }

    private static final class ConversationIdentity {
        final String aiConversationId;
        final String backgroundKnowledge;
        final boolean newSession;

        ConversationIdentity(String aiConversationId, String backgroundKnowledge, boolean newSession) {
            this.aiConversationId = aiConversationId;
            this.backgroundKnowledge = backgroundKnowledge;
            this.newSession = newSession;
        }
    }

    private static final class AttachStreamResult {

        private final String content;
        private final String runFinishedEventData;

        private AttachStreamResult(String content, String runFinishedEventData) {
            this.content = content;
            this.runFinishedEventData = runFinishedEventData;
        }

        private String getContent() {
            return content;
        }

        private String getRunFinishedEventData() {
            return runFinishedEventData;
        }
    }
}
