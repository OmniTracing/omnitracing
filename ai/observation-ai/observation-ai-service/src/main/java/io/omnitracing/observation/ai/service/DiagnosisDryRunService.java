package io.omnitracing.observation.ai.service;

import io.omnitracing.observation.ai.dto.decision.DryRunResult;
import io.omnitracing.observation.ai.facade.dto.AlertEvent;
import io.omnitracing.observation.ai.facade.dto.IncidentAnalysisDTO;

/**
 * 决策链路试算服务。
 *
 * @since M1.5 (规则引擎统一 Policy 模型)
 */
public interface DiagnosisDryRunService {

    /**
     * 模拟完整决策链路,返回命中结果与链路追踪。
     */
    DryRunResult dryRun(IncidentAnalysisDTO incidentAnalysisDTO);
}
