package io.omnitracing.observation.ai.dto.decision;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 策略排序请求:按传入 ID 顺序依次设置 priority。
 *
 * @since M1.5 (规则引擎统一 Policy 模型)
 */
@Data
public class PolicySortRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    private List<Long> ids;
}
