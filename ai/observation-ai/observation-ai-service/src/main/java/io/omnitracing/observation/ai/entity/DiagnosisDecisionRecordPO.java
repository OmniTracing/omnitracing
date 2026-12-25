package io.omnitracing.observation.ai.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.util.Date;

/**
 * 决策结果审计 PO。
 *
 * <p>记录一条原始告警经过决策层后的快照:是否触发/复用/跳过、命中规则、跳过原因、关联会话。</p>
 *
 * @since M2.2 (恢复 decision_record)
 */
@Data
@TableName("obs_ai_diagnosis_decision_record")
public class DiagnosisDecisionRecordPO implements Serializable {

    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 原始告警id
     */
    private String alertEventId;

    /**
     * 故障id
     */
    private String incidentId;

    /**
     * TRIGGER/REUSE/IGNORE/LIMITED/DEGRADED
     */
    private String decision;

    /**
     * 命中规则id
     */
    private Long hitRuleId;

    /**
     * 跳过/限流/降级原因码
     */
    private String skipReasonCode;

    /**
     * 跳过原因描述
     */
    private String skipReasonDesc;

    /**
     * REUSE 决策关联的已有 AI conversation ID
     */
    private String linkedConversationId;

    /**
     * 创建时间
     */
    private Date createdAt;
}
