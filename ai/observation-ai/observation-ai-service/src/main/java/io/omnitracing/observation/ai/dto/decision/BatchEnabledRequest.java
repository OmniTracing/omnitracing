package io.omnitracing.observation.ai.dto.decision;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 批量启停请求。
 *
 * @since M2.0 (Story diagnosis-trigger-rule-management Phase 7)
 */
@Data
public class BatchEnabledRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 规则 ID 列表 */
    private List<Long> ids;

    /** 目标启用状态 */
    private Boolean enabled;
}
