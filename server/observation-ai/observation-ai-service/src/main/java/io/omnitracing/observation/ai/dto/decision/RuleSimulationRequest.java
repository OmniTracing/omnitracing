package io.omnitracing.observation.ai.dto.decision;

import io.omnitracing.observation.ai.facade.dto.IncidentAnalysisDTO;
import lombok.Data;

import java.io.Serializable;

/**
 * 规则模拟请求(编辑态预览,不落库)。
 *
 * @since M2.0 (Story diagnosis-trigger-rule-management Phase 6)
 */
@Data
public class RuleSimulationRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 候选规则 */
    private PolicyCreateRequest rule;

    /** 插入位置(优先级) */
    private Integer targetPriority;

    /** 测试数据 */
    private IncidentAnalysisDTO incident;

    /** 编辑场景下当前规则 ID(用于从快照中排除旧版本,避免旧规则与候选竞争) */
    private Long existingId;
}
