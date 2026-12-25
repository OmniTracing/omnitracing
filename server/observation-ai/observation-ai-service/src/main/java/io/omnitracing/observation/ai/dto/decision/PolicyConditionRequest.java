package io.omnitracing.observation.ai.dto.decision;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 策略条件创建/更新请求(字段对齐 common MatchCondition)。
 *
 * @since M1.6 (condition 回退 common 库)
 */
@Data
public class PolicyConditionRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 字段名 */
    private String key;

    /** 算子,common MatchConditionOperEnum name(IN/NOT_IN/GREATER_THAN/...) */
    private String oper;

    /** 期望值列表;标量算子单元素,IN/NOT_IN 多元素 */
    private List<String> vals;
}
