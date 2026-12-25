package io.omnitracing.observation.ai.dto.decision;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * dry-run 单步链路追踪。
 *
 * @since M1.5 (规则引擎统一 Policy 模型)
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DryRunTrace implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 步骤名: switch / activeSession / rateLimit / rule */
    private String step;

    /** 是否通过该步骤 */
    private Boolean passed;

    /** 命中的策略 ID */
    private Long hitPolicyId;

    /** 策略动作 */
    private String action;

    /** 补充描述 */
    private String message;
}
