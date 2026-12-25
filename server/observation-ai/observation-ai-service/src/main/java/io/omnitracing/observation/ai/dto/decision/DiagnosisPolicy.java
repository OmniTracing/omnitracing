package io.omnitracing.observation.ai.dto.decision;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 诊断触发规则领域对象。
 *
 * <p>由 {@code obs_ai_diagnosis_rule} 组装而来，是决策引擎消费的内存对象。</p>
 *
 * @since M1.5 (规则引擎统一 Policy 模型)
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DiagnosisPolicy implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private PolicyType policyType;
    private String name;
    private boolean enabled;
    private int priority;
    private String action;
    private String description;

    /** 条件组;空条件组且 logicOp=AND 时恒为 true */
    private ConditionGroup conditionGroup;
}
