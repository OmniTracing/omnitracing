package io.omnitracing.observation.ai.dto.decision;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;

/**
 * 单个匹配条件(领域模型,与 common MatchCondition 字段对齐)。
 *
 * <p>作为 {@code obs_ai_diagnosis_rule.conditions} JSON 的反序列化目标
 * (common {@code io.omnitracing.common.util.match.MatchCondition} 无无参构造,
 * 不可直接 Jackson 反序列化,故用本项目 DTO 中转)。求值时由
 * {@code RuleConditionEvaluator} 转为 common {@code MatchCondition} 调 {@code doMatch}。</p>
 *
 * <p>字段对齐 common MatchCondition:key / oper / vals。</p>
 *
 * @since M1.6 (condition 回退 common 库)
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MatchCondition implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 字段名,如 severity / serviceName / title / labels.xxx */
    private String key;

    /** 算子,取 common {@code MatchConditionOperEnum} name:
     *  IN / NOT_IN / GREATER_THAN / GREATER_THAN_OR_EQUAL_TO / LESS_THAN / LESS_THAN_OR_EQUAL_TO */
    private String oper;

    /** 期望值列表(全部字符串);标量算子单元素,IN/NOT_IN 多元素 */
    private List<String> vals;
}
