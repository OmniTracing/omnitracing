package io.omnitracing.observation.ai.dto.decision;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 规则校验问题。
 *
 * @since M2.0 (Story diagnosis-trigger-rule-management Phase 5)
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RuleValidationIssue implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 稳定问题码(如 RULE_DUPLICATE) */
    private String code;

    /** 严重级别(ERROR/WARNING/INFO) */
    private String severity;

    /** 问题字段路径(如 conditions[1].oper) */
    private String fieldPath;

    /** 关联的已有规则 ID */
    private Long relatedRuleId;

    /** 问题描述 */
    private String message;
}
