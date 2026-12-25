package io.omnitracing.observation.ai.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.omnitracing.observation.ai.entity.base.BaseEntity;
import io.omnitracing.observation.ai.enums.AnalysisStatusEnum;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * @date 2026/6/30
 * @description 系统自动生成的故障初始排查报告实体
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("obs_ai_incident_analysis_record")
@NoArgsConstructor
public class AiIncidentAnalysisRecord extends BaseEntity {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * AI 对话id(UUID 字符串,与 aiSessionId 同值)
     */
    private String aiConversationId;

    /**
     * 和第三方平台的AI对话记录id
     */
    private String aiSessionId;

    /**
     * 分析状态：PENDING/RUNNING/DONE/FAILED/CANCELLED/LIMITED/SKIPPED/DEGRADED
     * @see AnalysisStatusEnum
     */
    private String aiAnalysisStatus;

    /**
     * 故障id
     */
    private String incidentId;

    /**
     * 分析摘要
     */
    private String analysisSummary;

    /**
     * 简化后的诊断结论
     */
    private String simplificationSummary;

    /**
     * 开始生成时间
     */
    private LocalDateTime startedAt;

    /**
     * 完成时间
     */
    private LocalDateTime completedAt;

    /**
     * Knot message_id（完成时回填）
     */
    private String remoteMessageId;

    /**
     * 错误码
     */
    private String errorCode;

    /**
     * 错误信息
     */
    private String errorMessage;

    /**
     * 命中规则id
     */
    private Long hitRuleId;

    /**
     * Agent 任务重试次数(启动巡检递增);合并自原 obs_ai_diagnosis_agent_task.retry_count
     */
    private Integer retryCount;

    /**
     * 乐观锁出队版本号;合并自原 obs_ai_diagnosis_agent_task.lock_version
     */
    private Integer lockVersion;

    /**
     * 持锁者标识(机器/进程);合并自原 obs_ai_diagnosis_agent_task.lease_owner
     */
    private String leaseOwner;

    /**
     * 租约到期时间;合并自原 obs_ai_diagnosis_agent_task.lease_expires_at
     */
    private LocalDateTime leaseExpiresAt;
}
