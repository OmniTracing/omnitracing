package io.omnitracing.observation.ai.dto.decision;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

/**
 * 策略详情视图(含条件行)。
 *
 * @since M1.5 (规则引擎统一 Policy 模型)
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class PolicyDetailVO extends PolicyVO {

    private static final long serialVersionUID = 1L;

    private List<PolicyConditionVO> conditions;

    /** 是否匹配全部(恒真);matchAll=true 时 conditions 为空 */
    private Boolean matchAll;

    /** 人类可读的条件摘要 */
    private String conditionSummary;

    /** 静态告警列表(分页结果中计算,单条查询时为 null) */
    private List<String> warnings;
}
