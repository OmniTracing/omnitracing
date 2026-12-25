package io.omnitracing.observation.ai.dto.decision;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;

/**
 * 规则模拟结果。
 *
 * @since M2.0 (Story diagnosis-trigger-rule-management Phase 6)
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RuleSimulationResult implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 候选规则是否命中 */
    private Boolean candidateMatched;

    /** 候选规则逐条件命中详情 */
    private List<ConditionResult> conditionResults;

    /** 最终命中规则 ID(候选命中时为 null) */
    private Long finalHitRuleId;

    /** 候选规则是否为最终命中 */
    private Boolean candidateFinalHit;

    /** 最终命中规则的动作 */
    private String finalAction;

    /** 候选规则是否被遮蔽 */
    private Boolean shadowed;

    /** 遮蔽候选规则的规则 ID */
    private Long shadowedByRuleId;

    /**
     * 单个条件命中详情。
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ConditionResult implements Serializable {

        private static final long serialVersionUID = 1L;

        /** 条件索引(从 0 开始) */
        private Integer index;

        /** 字段名 */
        private String key;

        /** 算子 */
        private String operator;

        /** 实际值(从 incident 展平获取) */
        private String actualValue;

        /** 期望值列表 */
        private List<String> expectedValues;

        /** 是否匹配 */
        private Boolean matched;
    }
}
