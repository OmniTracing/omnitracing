package io.omnitracing.observation.ai.dto.decision;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * dry-run 试算结果。
 *
 * @since M1.5 (规则引擎统一 Policy 模型)
 */
@Data
public class DryRunResult implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 最终决策: TRIGGER / IGNORE / REUSE / LIMITED */
    private String decision;

    /** 命中的策略 ID */
    private Long hitPolicyId;

    /** 策略动作 */
    private String action;

    /** 跳过原因码 */
    private String skipReasonCode;

    /** 跳过原因描述 */
    private String skipReasonDesc;

    /** 链路追踪 */
    private List<DryRunTrace> trace;
}
