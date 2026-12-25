package io.omnitracing.observation.ai.service;

import com.baomidou.mybatisplus.extension.service.IService;
import io.omnitracing.observation.ai.entity.AiIncidentAnalysisRecord;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.Date;
import java.util.List;

/**
 * @date 2026/6/30
 * @description 系统自动生成的故障初始排查报告服务
 */
public interface AiIncidentAnalysisRecordService extends IService<AiIncidentAnalysisRecord> {


    /**
     * 更新故障结论
     *
     * @param aiConversationId
     * @param analysisSummary
     * @return
     */
    boolean updateAnalysisSummary(String aiConversationId, String analysisSummary);

    /**
     * 更新状态为完成
     *
     * @param aiConversationId
     * @param remoteMessageId
     * @return
     */
    boolean updateStatusToFinish(String aiConversationId,String remoteMessageId);

    /**
     * 更新状态为运行中
     *
     * @param aiConversationId
     * @return
     */
    boolean updateStatusToRunning(String aiConversationId);

    /**
     * 更新状态为失败
     *
     * @param aiConversationId
     * @return
     */
    boolean updateStatusToFailed(String aiConversationId);

    /**
     * CAS更新状态
     *
     * @param sessionId
     * @param fromStatus
     * @param toStatus
     * @param remoteMessageId
     * @param errorCode
     * @param errorMessage
     * @return
     */
    boolean casUpdateStatus(String sessionId, String fromStatus, String toStatus, String remoteMessageId,
                        String errorCode,
                        String errorMessage);

    /**
     * 乐观锁出队:把 PENDING 任务置 RUNNING 并占据租约。
     * 命中行数 0 表示已被抢/状态已变。
     *
     * @param sessionId       和第三方平台的AI对话记录id
     * @param expectedVersion 期望的 lock_version(CAS 条件)
     * @param leaseOwner      持锁者标识(机器/进程)
     * @param leaseExpiresAt  租约到期时间
     * @return 命中行数(1=抢占成功,0=失败)
     */
    int acquireLease(String sessionId, Integer expectedVersion, String leaseOwner, Date leaseExpiresAt);

    /**
     * 创建故障分析记录（初始状态为 PENDING）
     *
     * @param aiConversationId      和第三方平台的AI对话记录id(varchar(64))
     * @param aiConversationId AI 对话id(UUID 字符串,与 aiSessionId 同值)
     * @param incidentId       故障id
     * @param hitRuleId        决策命中的规则 ID(可空,兜底触发时为 null)
     * @return 创建的分析记录
     */
    AiIncidentAnalysisRecord createRecord(String aiConversationId, String incidentId, Long hitRuleId);


    void updateStatus(Long id, String status);

    void markStarted(Long id, LocalDateTime startedAt);

    void markCompleted(Long id, LocalDateTime completedAt);

    AiIncidentAnalysisRecord getByAiSessionId(String aiSessionId);

    AiIncidentAnalysisRecord getByIncidentId(String incidentId);

    List<AiIncidentAnalysisRecord> listByIncidentId(String incidentId);

    /**
     * 返回 {@code incidentIds} 中"已完成预诊断"的子集。
     *
     * <p>判定口径与原 Dubbo {@code AnalysisSummaryFacadeImpl#getBatchAnalysisSummary} 完全一致：
     * 未删除、状态为 DONE、且 {@code analysis_summary} 非空白。结构化结论是异步生成的，
     * 不作为"已预诊断"依据。
     *
     * @param incidentIds 待判定的故障 ID；为空时返回空集合，不访问数据库
     */
    java.util.Set<String> findDiagnosedIncidentIds(List<String> incidentIds);

    String getAnalysisContent(String aiSessionId);

    String getAnalysisSummary(String aiConversationId);

    /**
     * 根据分析记录获取其会话ID（跨表查询）
     * ai_conversation_id 为对话ID，通过 incident_id → obs_ai_analysis_user_record 查找 sessionId
     *
     * @param record 分析记录
     * @return sessionId，查不到返回null
     */
    Long getSessionIdByRecord(AiIncidentAnalysisRecord record);

    /**
     * 逻辑删除分析记录
     *
     * @param id 主键ID
     */
    void deleteById(Long id);

    /**
     * 条件写入 workflow 结构化结论。
     * 仅当记录未删除、状态为 DONE 且无已有结果时写入,不会覆盖。
     *
     * @param aiConversationId 会话 ID(对应 ai_conversation_id)
     * @param workflowResult   workflow 结论 JSON 字符串
     * @return 命中行数(1=成功写入,0=条件不满足)
     */
    int saveWorkflowResult(String aiConversationId, String workflowResult);
}