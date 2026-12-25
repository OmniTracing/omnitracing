package io.omnitracing.observation.ai.service.impl;

import io.omnitracing.observation.ai.dto.chat.SaveMessageRequestDTO;
import io.omnitracing.observation.ai.entity.AiAnalysisUserRecord;
import io.omnitracing.observation.ai.entity.AiIncidentAnalysisRecord;
import io.omnitracing.observation.ai.entity.AiMessageRelation;
import io.omnitracing.observation.ai.entity.DiagnosisConversationPO;
import io.omnitracing.observation.ai.enums.AnalysisStatusEnum;
import io.omnitracing.observation.ai.enums.ChatTypeEnum;
import io.omnitracing.observation.ai.enums.SenderTypeEnum;
import io.omnitracing.observation.ai.service.AiAnalysisUserRecordService;
import io.omnitracing.observation.ai.service.AiIncidentAnalysisRecordService;
import io.omnitracing.observation.ai.service.AiMessageRecordService;
import io.omnitracing.observation.ai.service.AiMessageRelationService;
import io.omnitracing.observation.ai.service.diagnosis.client.DiagnosisConversationService;
import io.omnitracing.observation.ai.utils.AssertUtils;
import io.omnitracing.observation.ai.utils.SseExtractUtils;
import io.omnitracing.observation.ai.vo.AnalysisStatusVO;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.util.concurrent.TimeUnit;


/**
 * 故障分析提交异步处理服务（纯查看入口）
 *
 * <h3>核心原则</h3>
 * <ul>
 *   <li>Kafka 是唯一的分析触发源，只创建 incident_analysis_record</li>
 *   <li>message_relation 按需创建：用户首次 submit 时创建，避免为不查看的用户浪费存储</li>
 *   <li>DONE 分支从 diagnosis_conversation 提取 Agent 纯文本回复，写入 message_record</li>
 * </ul>
 *
 * @date 2026/7/1
 */
@Slf4j
@Service
public class IncidentAnalysisAsyncService {

    @Resource
    private AiAnalysisUserRecordService userRecordService;

    @Resource
    private AiIncidentAnalysisRecordService analysisRecordService;

    @Resource
    private AiMessageRelationService messageRelationService;

    @Resource
    private AiMessageRecordService messageRecordService;

    @Resource
    private DiagnosisConversationService conversationService;

    /**
     * 注入自身代理，用于同类内调用 @Async 方法使其走 AOP 代理
     */
    @Lazy
    @Resource
    private IncidentAnalysisAsyncService self;

    @Autowired
    private RedissonClient redissonClient;

    /**
     * 同步获取或创建 sessionId，保证 AlertHub 能拿到有效值。
     * DONE 分支的写库操作（userRecord + messageRecord）通过 self.processDoneAsync 异步执行。
     */
    public Long processSubmit(String incidentId, String username) {

        //redis加锁 防重复
        AssertUtils.notNull(incidentId, "incidentId不能为空");
        AssertUtils.notBlank(username, "username不能为空");
        String lockKey = "submit:session:" + username + ":" + incidentId;
        RLock lock = null;
        try {
            lock = redissonClient.getLock(lockKey);
            boolean lockStatus = lock.tryLock(10, TimeUnit.SECONDS);
            AssertUtils.isTrue(lockStatus, "获取锁失败,lockKey:" + lockKey);
            AiAnalysisUserRecord userRecord = userRecordService.getByIncidentIdAndUsername(incidentId, username);
            if (userRecord != null) {
                Long existingSessionId = userRecord.getSessionId();
                if (existingSessionId != null) {
                    return existingSessionId;
                }
                // sessionId 为 null 的脏数据，继续走下面逻辑创建新 session
                log.warn("[Submit] 已有 userRecord 但 sessionId 为 null, 重新创建, incidentId={}, username={}", incidentId, username);
            }
            // 核心写操作（幂等检查 + createRelation + saveRecord）放在独立事务中
            Long sessionId = self.createUserSession(incidentId, username);
            // 查AnalysisRecord表的状态，如果是DONE状态，写入message_record表（用户提问内容 + ai结论内容）
            AiIncidentAnalysisRecord record = analysisRecordService.getByIncidentId(incidentId);
            if (record == null) {
                return sessionId;  // 分析记录尚未生成，直接返回 sessionId
            }
            String status = record.getAiAnalysisStatus();
            if (AnalysisStatusEnum.DONE.getCode().equals(status)) {
                self.processDone(incidentId, username, sessionId, record);
            }
            return sessionId;
        } catch (InterruptedException e) {
            log.error("获取锁失败，跳过处理", e);
            throw new RuntimeException(e);
        } finally {
                lock.unlock();
        }
    }

    /**
     * 提交诊断报告到对话记录中
     *
     * @param incidentId
     * @param username
     * @return
     */
    @Transactional(rollbackFor = Exception.class)
    public Long submitAnalysisSummaryToSession(String incidentId, String username,AiIncidentAnalysisRecord record) {
        String title = "请帮我诊断故障-" + incidentId;
        AiMessageRelation relation = messageRelationService.createRelation(title, username);
        self.processDone(incidentId, username, relation.getSessionId(), record);
        return relation.getSessionId();
    }

    /**
     * 事务方法：幂等检查 + 创建 message_relation + 写入 analysis_user_record。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long createUserSession(String incidentId, String username) {
        // 初始化message_relation表
        String title = "请帮我诊断故障-" + incidentId;
        AiMessageRelation relation = messageRelationService.createRelation(title, username);
        // 尝试写入analysis_user_record表，如果有重复键问题，就直接返回已有的sessionId
        return userRecordService.saveRecord(incidentId, username, relation.getSessionId()).getSessionId();
    }

    /**
     * DONE 分支异步写库 提取诊断内容到 message_record。
     */
    @Transactional(rollbackFor = Exception.class)
    public void processDone(String incidentId, String username, Long sessionId, AiIncidentAnalysisRecord record) {
        // 防并发重复写入 messageRecord
        Integer maxSeqNo = messageRecordService.getMaxSeqNo(sessionId);
        if (maxSeqNo > 0) {
            log.info("messageRecord 已存在(幂等跳过), incidentId={}, username={}, sessionId={}", incidentId, username, sessionId);
            return;
        }
        saveDiagnosisContentToMessageRecord(record, sessionId, username);
    }


    /**
     * 根据原始状态构造响应 VO，自动计算 actionType
     */
    public AnalysisStatusVO getAnalysisStatusVO(String incidentId) {
        AiIncidentAnalysisRecord record = analysisRecordService.getByIncidentId(incidentId);
        if (record == null) {
            return new AnalysisStatusVO(incidentId, ChatTypeEnum.NORMAL_CHAT.getCode(), null);
        }
        String conversationId = null;
        String status = record.getAiAnalysisStatus();
        String actionType;

        if (AnalysisStatusEnum.DONE.getCode().equals(status)) {
            //查看结果-已经分析好了
            actionType = ChatTypeEnum.VIEW_RESULT.getCode();
            conversationId = record.getAiConversationId();
        } else if (AnalysisStatusEnum.RUNNING.getCode().equals(status)) {
            //实时分析
            actionType = ChatTypeEnum.ATTACH_STREAM.getCode();
            conversationId = record.getAiConversationId();
        } else {
            //调用ask接口，正常对话
            actionType = ChatTypeEnum.NORMAL_CHAT.getCode();
        }
        return new AnalysisStatusVO(incidentId, actionType, conversationId);
    }

    /**
     * 从 obs_ai_diagnosis_conversation 表读取 Agent 完整 AG-UI 协议事件流 JSON，
     * 剔除 HEARTBEAT、TOOL_CALL_*、RUN_STARTED 等无效流式事件，
     * 只保留 eventType=TEXT_MESSAGE_CONTENT 的纯文本内容，写入 message_record。
     * <p>兼容策略：当诊断内容格式异常无法提取时，将分析状态置为 FAILED，
     * 让用户走 NORMAL_CHAT 追问重新触发 Knot 流式输出，而非直接展示错误。</p>
     */
    private void saveDiagnosisContentToMessageRecord(AiIncidentAnalysisRecord record, Long sessionId, String username) {
        String aiConversationId = record.getAiConversationId();
        if (aiConversationId == null) {
            log.warn("[Submit] aiConversationId 为空, incidentId={}", record.getIncidentId());
            throw new RuntimeException("分析记录中 aiConversationId 为空");
        }
        DiagnosisConversationPO conversation = conversationService.getLatestConversation(aiConversationId);
        if (conversation == null || conversation.getFullContent() == null) {
            log.warn("[Submit] diagnosis_conversation 记录不存在或内容为空, aiConversationId={}", aiConversationId);
            throw new RuntimeException("诊断会话内容不存在或为空");
        }
        try {
            String plainText;
            try {
                plainText = SseExtractUtils.extractPlainTextFromFullContent(conversation.getFullContent());
            } catch (Exception parseEx) {
                log.warn("[Submit] fullContent JSON 解析失败, aiConversationId={}, err={}",
                        aiConversationId, parseEx.toString());
                plainText = "";
            }
            if (plainText.isEmpty()) {
                log.warn("[Submit] fullContent 解析后无有效文本(格式兼容降级), 状态置为 FAILED 引导用户追问, aiConversationId={}, incidentId={}",
                        aiConversationId, record.getIncidentId());
                // 将分析状态置为 FAILED，getAnalysisStatusVO 返回 NORMAL_CHAT，引导用户重新提问
                analysisRecordService.updateStatus(record.getId(), AnalysisStatusEnum.FAILED.getCode());
                return;
            }
            SaveMessageRequestDTO dto_1 = new SaveMessageRequestDTO();
            dto_1.setSessionId(sessionId);
            dto_1.setSenderType(SenderTypeEnum.USER.getCode());
            dto_1.setSender(username);
            dto_1.setContent("请分析以下故障：\n" + record.getIncidentId());
            messageRecordService.createMessage(dto_1);
            SaveMessageRequestDTO dto_2 = new SaveMessageRequestDTO();
            dto_2.setSessionId(sessionId);
            dto_2.setSenderType(SenderTypeEnum.AI.getCode());
            dto_2.setSender("Knot");
            dto_2.setContent(plainText);
            messageRecordService.createMessage(dto_2);
            log.info("[Submit] Agent 诊断内容已写入 message_record, sessionId={}, contentLength={}",
                    sessionId, plainText.length());
        } catch (Exception e) {
            log.error("[Submit] 提取诊断内容失败，事务回滚, aiConversationId={}, err={}",
                    aiConversationId, e.toString());
            throw new RuntimeException("提取诊断内容失败", e);
        }
    }


}