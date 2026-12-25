package io.omnitracing.observation.ai.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import io.omnitracing.observation.ai.entity.AiIncidentAnalysisRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.util.Date;
import java.util.List;

/**
 * @date 2026/6/30
 * @description 系统自动生成的故障初始排查报告表
 */
@Mapper
public interface AiIncidentAnalysisRecordMapper extends BaseMapper<AiIncidentAnalysisRecord> {

    /**
     * 回填完整诊断回复到 analysis_summary(任务完成时调用,最佳 effort)。
     *
     * @param aiConversationId       会话 ID(对应 ai_session_id,UUID 字符串)
     * @param analysisSummary 完整回复文本(text_delta 累积)
     * @return 命中行数
     */
    @Update("UPDATE obs_ai_incident_analysis_record SET analysis_summary=#{analysisSummary}, "
            + "updated_at=NOW() WHERE ai_conversation_id=#{aiConversationId}")
    int updateAnalysisSummary(@Param("aiConversationId") String aiConversationId,
                              @Param("analysisSummary") String analysisSummary);

    /**
     * 分析状态 CAS 写入。仅当当前 ai_analysis_status 匹配 fromStatus 才更新。
     *
     * <p>P2-E02:completed_at 仅在 toStatus 为终态(DONE/FAILED/CANCELLED/SKIPPED/LIMITED/DEGRADED)
     * 时写入;PENDING→RUNNING 等中间转换不标记完成时间,避免运行中会话带有完成时间影响超时/审计判断。
     * RUN 起始时间 started_at 也仅在进入 RUNNING 时写入。</p>
     *
     * @param sessionId       会话 ID(对应 ai_session_id,UUID 字符串)
     * @param fromStatus      期望的当前状态(通常 running/pending)
     * @param toStatus        目标状态(done/failed/cancelled/limited/...)
     * @param remoteMessageId Knot message_id(可空,完成时回填)
     * @param errorCode       错误码(可空)
     * @param errorMessage    错误信息(可空)
     * @return 命中行数(1=成功,0=状态已变,本次回写放弃)
     */
    @Update("UPDATE obs_ai_incident_analysis_record SET ai_analysis_status=#{toStatus}, "
            + "remote_message_id=#{remoteMessageId}, error_code=#{errorCode}, error_message=#{errorMessage}, "
            + "completed_at=CASE WHEN #{toStatus} IN ('DONE','FAILED','CANCELLED','SKIPPED','LIMITED','DEGRADED') THEN NOW() ELSE completed_at END, "
            + "started_at=CASE WHEN #{toStatus}='RUNNING' AND started_at IS NULL THEN NOW() ELSE started_at END, "
            + "updated_at=NOW() "
            + "WHERE ai_conversation_id=#{aiConversationId} AND ai_analysis_status=#{fromStatus}")
    int casUpdateStatus(@Param("aiConversationId") String aiConversationId,
                        @Param("fromStatus") String fromStatus,
                        @Param("toStatus") String toStatus,
                        @Param("remoteMessageId") String remoteMessageId,
                        @Param("errorCode") String errorCode,
                        @Param("errorMessage") String errorMessage);

    /**
     * 乐观锁出队:把 pending 任务置 running 并占据租约。命中行数 0 表示已被抢/状态已变。
     *
     * <p>合并自原 {@code DiagnosisAgentTaskMapper.acquireLease},定位字段从 {@code id} 改为
     * {@code ai_session_id}(合并后 incident.id 无业务语义,出队按会话定位)。
     * MySQL 5.7 不支持 {@code SKIP LOCKED},任务出队用乐观锁 {@code lock_version} CAS。</p>
     *
     * @param sessionId       会话 ID(对应 ai_session_id,UUID 字符串)
     * @param expectedVersion 期望的 lock_version(CAS 条件)
     * @param leaseOwner      持锁者标识(机器/进程)
     * @param leaseExpiresAt  租约到期时间
     * @return 命中行数(1=抢占成功,0=失败)
     */
    @Update("UPDATE obs_ai_incident_analysis_record SET ai_analysis_status='RUNNING', "
            + "lease_owner=#{leaseOwner}, lease_expires_at=#{leaseExpiresAt}, "
            + "lock_version=lock_version+1, updated_at=NOW() "
            + "WHERE ai_conversation_id=#{aiConversationId} AND lock_version=#{expectedVersion} "
            + "AND ai_analysis_status='PENDING'")
    int acquireLease(@Param("aiConversationId") String aiConversationId,
                     @Param("expectedVersion") Integer expectedVersion,
                     @Param("leaseOwner") String leaseOwner,
                     @Param("leaseExpiresAt") Date leaseExpiresAt);

    /**
     * 启动巡检重置悬挂任务:把过期 RUNNING 任务置回 PENDING 并递增 retry_count。
     *
     * <p>合并后单 SQL 完成状态重置 + 重试计数 +1(原 {@code StartupRecoveryRunner} 仅 CAS 状态不动 retry_count,
     * 合并后需在同一 SQL 内增量 retry_count 以便后续 max-attempts 判定)。
     * 清空 lease 与错误字段,避免残留影响下一次出队/审计。</p>
     *
     * @param aiConversationId 会话 ID(对应 ai_session_id,UUID 字符串)
     * @param now       当前时间(用于判定 lease_expires_at 过期)
     * @return 命中行数(1=重置成功,0=状态已变或未过期)
     */
    @Update("UPDATE obs_ai_incident_analysis_record SET ai_analysis_status='PENDING', "
            + "retry_count=retry_count+1, lease_owner=NULL, lease_expires_at=NULL, "
            + "error_code=NULL, error_message=NULL, updated_at=NOW() "
            + "WHERE ai_conversation_id=#{aiConversationId} AND ai_analysis_status='RUNNING' "
            + "AND lease_expires_at<#{now}")
    int resetForRetry(@Param("aiConversationId") String aiConversationId,
                      @Param("now") Date now);

    /** 逻辑删除记录（is_deleted = id） */
    @org.apache.ibatis.annotations.Update("UPDATE obs_ai_incident_analysis_record SET is_deleted = #{id} WHERE id = #{id}")
    int logicDeleteById(@Param("id") Long id);

    /**
     * 条件写入 simplification_summary:仅当记录未删除、状态为 DONE 且该字段为空时写入。
     * 命中行数 0 表示条件不满足(已删除/非 DONE/已有结果),不会覆盖已有结果。
     *
     * @param aiConversationId 会话 ID(对应 ai_conversation_id,UUID 字符串)
     * @param workflowResult   Dify workflow 结构化结论 JSON
     * @return 命中行数(1=成功写入,0=条件不满足)
     */
    @Update("UPDATE obs_ai_incident_analysis_record SET simplification_summary=#{workflowResult}, "
            + "updated_at=NOW() "
            + "WHERE ai_conversation_id=#{aiConversationId} AND is_deleted=0 "
            + "AND ai_analysis_status='DONE' AND simplification_summary IS NULL")
    int casUpdateWorkflowResult(@Param("aiConversationId") String aiConversationId,
                                @Param("workflowResult") String workflowResult);

}
