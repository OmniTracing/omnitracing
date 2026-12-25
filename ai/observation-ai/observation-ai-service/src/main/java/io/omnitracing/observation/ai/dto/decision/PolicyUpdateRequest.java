package io.omnitracing.observation.ai.dto.decision;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 策略更新请求。
 *
 * @since M1.5 (规则引擎统一 Policy 模型)
 */
@Data
public class PolicyUpdateRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    private String name;
    private Integer priority;
    private String logicOp;
    private String action;
    private String description;
    private List<PolicyConditionRequest> conditions;

    /**
     * 是否匹配全部(true 时忽略 conditions,恒真匹配)。
     */
    private Boolean matchAll = false;
}
