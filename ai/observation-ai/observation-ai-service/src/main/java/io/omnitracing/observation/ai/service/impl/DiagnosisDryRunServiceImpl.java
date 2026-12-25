package io.omnitracing.observation.ai.service.impl;

import io.omnitracing.observation.ai.config.DiagnosisAppConfig;
import io.omnitracing.observation.ai.dto.decision.DiagnosisPolicy;
import io.omnitracing.observation.ai.dto.decision.DryRunResult;
import io.omnitracing.observation.ai.dto.decision.DryRunTrace;
import io.omnitracing.observation.ai.entity.AiIncidentAnalysisRecord;
import io.omnitracing.observation.ai.enums.DiagnosisDecisionEnum;
import io.omnitracing.observation.ai.enums.DiagnosisLifecycleStatus;
import io.omnitracing.observation.ai.enums.SkipReasonCode;
import io.omnitracing.observation.ai.facade.dto.IncidentAnalysisDTO;
import io.omnitracing.observation.ai.service.AiIncidentAnalysisRecordService;
import io.omnitracing.observation.ai.service.ConditionEvaluator;
import io.omnitracing.observation.ai.service.DiagnosisDryRunService;
import io.omnitracing.observation.ai.service.DiagnosisPolicyService;
import io.omnitracing.observation.ai.utils.AssertUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * {@link DiagnosisDryRunService} 默认实现。
 *
 * <p>模拟完整决策链路,不实际创建会话、不真正消耗限流配额。</p>
 *
 * @since M1.5 (规则引擎统一 Policy 模型)
 */
@Service
public class DiagnosisDryRunServiceImpl implements DiagnosisDryRunService {

    @Resource
    private DiagnosisAppConfig appConfig;

    @Resource
    private AiIncidentAnalysisRecordService recordService;

    @Resource
    private DiagnosisPolicyService policyService;

    @Resource
    private ConditionEvaluator evaluator;

    @Override
    public DryRunResult dryRun(IncidentAnalysisDTO incidentAnalysisDTO) {
        AssertUtils.notNull(incidentAnalysisDTO, "incidentAnalysisDTO is null");
        AssertUtils.notNull(incidentAnalysisDTO.getIncidentId(), "incidentId is null");

        List<DryRunTrace> trace = new ArrayList<>();
        DryRunResult result = new DryRunResult();

        // 1. 总开关
        if (!appConfig.isEnabled()) {
            trace.add(DryRunTrace.builder().step("switch").passed(false).message("diagnosis.enabled=false").build());
            result.setDecision(DiagnosisDecisionEnum.IGNORE.name());
            result.setSkipReasonCode(SkipReasonCode.SWITCH_OFF.name());
            result.setSkipReasonDesc("diagnosis.enabled=false");
            result.setTrace(trace);
            return result;
        }
        trace.add(DryRunTrace.builder().step("switch").passed(true).build());

        // 2. 活跃会话复用（与真实决策保持相同的历史记录优先语义）
        List<AiIncidentAnalysisRecord> records =
                recordService.listByIncidentId(incidentAnalysisDTO.getIncidentId());
        AiIncidentAnalysisRecord reusableRecord = records == null
                ? null
                : records.stream()
                        .filter(Objects::nonNull)
                        .filter(record -> DiagnosisLifecycleStatus.isReusableStatus(
                                record.getAiAnalysisStatus()))
                        .filter(record -> StringUtils.isNotBlank(record.getAiConversationId()))
                        .findFirst()
                        .orElse(null);
        String activeSessionId = reusableRecord == null
                ? null
                : reusableRecord.getAiConversationId();
        trace.add(DryRunTrace.builder()
                .step("activeSession")
                .passed(reusableRecord == null)
                .message(activeSessionId == null ? null : "reuse session=" + activeSessionId)
                .build());
        if (reusableRecord != null) {
            result.setDecision(DiagnosisDecisionEnum.REUSE.name());
            result.setSkipReasonCode(SkipReasonCode.DUPLICATE.name());
            result.setSkipReasonDesc("reuse active public_initial session=" + activeSessionId);
            result.setTrace(trace);
            return result;
        }

        // 3. 限流(试算不实际消耗配额)
        trace.add(DryRunTrace.builder()
                .step("rateLimit")
                .passed(true)
                .message("dry-run skips real rate limit check")
                .build());

        // 4. 规则匹配
        List<DiagnosisPolicy> rules = policyService.findEnabledRules();
        if (rules != null) {
            for (DiagnosisPolicy rule : rules) {
                if (rule == null) {
                    continue;
                }
                if (!evaluator.matches(rule.getConditionGroup(), incidentAnalysisDTO)) {
                    continue;
                }
                String action = rule.getAction() == null ? "" : rule.getAction().trim().toLowerCase();
                trace.add(DryRunTrace.builder()
                        .step("rule")
                        .passed(true)
                        .hitPolicyId(rule.getId())
                        .action(action)
                        .build());
                result.setHitPolicyId(rule.getId());
                result.setAction(action);
                if ("skip".equals(action)) {
                    result.setDecision(DiagnosisDecisionEnum.IGNORE.name());
                    result.setSkipReasonCode(SkipReasonCode.RULE_HIT_SKIP.name());
                    result.setSkipReasonDesc("rule#" + rule.getId() + " action=skip");
                } else if ("proceed".equals(action)) {
                    result.setDecision(DiagnosisDecisionEnum.TRIGGER.name());
                    result.setSkipReasonDesc("rule#" + rule.getId() + " action=" + action);
                } else {
                    result.setDecision(DiagnosisDecisionEnum.IGNORE.name());
                    result.setSkipReasonCode(SkipReasonCode.NO_RULE_MATCH.name());
                    result.setSkipReasonDesc("unknown action='" + action + "' on rule#" + rule.getId());
                }
                result.setTrace(trace);
                return result;
            }
        }

        // 5. 兜底
        trace.add(DryRunTrace.builder().step("rule").passed(false).message("no rule matched").build());
        result.setDecision(DiagnosisDecisionEnum.IGNORE.name());
        result.setSkipReasonCode(SkipReasonCode.NO_RULE_MATCH.name());
        result.setSkipReasonDesc("no rule matched, default ignore");
        result.setTrace(trace);
        return result;
    }
}
