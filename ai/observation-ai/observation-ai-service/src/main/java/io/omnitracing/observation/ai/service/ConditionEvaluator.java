package io.omnitracing.observation.ai.service;

import io.omnitracing.observation.ai.dto.decision.ConditionGroup;
import io.omnitracing.observation.ai.facade.dto.IncidentAnalysisDTO;

/**
 * 诊断触发规则条件求值器。
 *
 * @since M1.5 (规则引擎统一 Policy 模型)
 */
public interface ConditionEvaluator {

    /**
     * 对结构化条件组求值。
     *
     * @param group
     * @param incidentAnalysisDTO
     * @return
     */
    boolean matches(ConditionGroup group, IncidentAnalysisDTO incidentAnalysisDTO);
}
