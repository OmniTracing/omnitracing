package io.omnitracing.observation.ai.service.diagnosis.client.handler;

import io.omnitracing.common.util.JsonUtils;
import io.omnitracing.observation.ai.dto.chat.AiMessageRecordExtDTO;
import io.omnitracing.observation.ai.dto.chat.KnotSseEventObj;
import io.omnitracing.observation.ai.dto.chat.SaveMessageRequestDTO;
import io.omnitracing.observation.ai.entity.AiMessageRecord;
import io.omnitracing.observation.ai.enums.AgentTypeEnum;
import io.omnitracing.observation.ai.enums.SenderTypeEnum;
import io.omnitracing.observation.ai.enums.StreamEventType;
import io.omnitracing.observation.ai.service.AiMessageRecordService;
import io.omnitracing.observation.ai.service.SseService;
import io.omnitracing.observation.ai.service.diagnosis.client.handler.abst.AbstractAgentStreamHandler;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * @date 2026/8/4
 * @description 用户对话agent回调处理
 */
@Slf4j
@Setter
public class UserChatAgentStreamHandler extends AbstractAgentStreamHandler {

    private SseService sseService;

    private Long userChatSessionId;

    private AiMessageRecordService messageRecordService;

    private static final String MESSAGE_SAVED_EVENT_NAME = "MESSAGE_SAVED";

    @Override
    protected void doOnEventCallBack(KnotSseEventObj knotSseEventObj) {
        String aiConversationId = ctx.getConversationId();
        //推送到前端
        sseService.sendToSession(aiConversationId, knotSseEventObj.getType(), JsonUtils.toString(knotSseEventObj));
    }

    @Override
    protected void doOnComplete(KnotSseEventObj knotSseEventObj) {
        String aiConversationId = ctx.getConversationId();
        try {
            // 先保存并推送本地 messageId，再发送 AG-UI 终止事件
            AiMessageRecord record = this.saveAiAnswerRecord(extractTextContent(), userChatSessionId, aiConversationId);
            this.sendMessageSavedEvent(aiConversationId, record);
            sseService.sendToSession(aiConversationId, knotSseEventObj.getType(), JsonUtils.toString(knotSseEventObj));
        } finally {
            sseService.complete(aiConversationId);
        }
    }

    @Override
    protected void doOnError(Throwable error) {
        sseService.complete(ctx.getConversationId());
    }

    /**
     * 通过 AG-UI CUSTOM 事件发送已落库消息的本地标识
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
     * @param content         消息内容
     * @param sessionId       会话ID
     * @param aiConversationId AI对话ID
     * @return 保存后的消息记录（含 messageId）；content 为空或 sessionId 为空时返回 null
     */
    private AiMessageRecord saveAiAnswerRecord(String content, Long sessionId, String aiConversationId) {
        if (StringUtils.isBlank(content) || sessionId == null) {
            return null;
        }
        log.info("对话:{},共累计:{}个字符", sessionId, content.length());
        SaveMessageRequestDTO saveMessageRequestDTO = SaveMessageRequestDTO.builder()
                .senderType(SenderTypeEnum.AI.getCode())
                .sender(AgentTypeEnum.KNOT.getCode())
                .sessionId(sessionId)
                .aiMessageRecordExtDTO(AiMessageRecordExtDTO.builder().aiConversationId(aiConversationId).build())
                .content(content)
                .build();
        return messageRecordService.createMessage(saveMessageRequestDTO);
    }
}
