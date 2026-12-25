package io.omnitracing.observation.ai.dto.decision;

import lombok.Data;

import java.io.Serializable;
import java.util.Date;

/**
 * 策略基础视图。
 *
 * @since M1.5 (规则引擎统一 Policy 模型)
 */
@Data
public class PolicyVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private String policyType;
    private String name;
    private Boolean enabled;
    private Integer priority;
    private String logicOp;
    private String action;
    private String description;
    private Date createdAt;
    private Date updatedAt;
}
