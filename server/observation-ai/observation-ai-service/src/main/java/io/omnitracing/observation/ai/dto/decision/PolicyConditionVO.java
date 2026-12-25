package io.omnitracing.observation.ai.dto.decision;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 策略条件视图(字段对齐 common MatchCondition)。
 *
 * @since M1.6 (condition 回退 common 库)
 */
@Data
public class PolicyConditionVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private String key;
    private String oper;
    private List<String> vals;
}
