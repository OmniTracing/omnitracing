package io.omnitracing.observation.ai.service.impl;

import io.omnitracing.observation.ai.dto.decision.DiagnosisDecision;
import io.omnitracing.observation.ai.dto.decision.DiagnosisPolicy;
import io.omnitracing.observation.ai.entity.AiIncidentAnalysisRecord;
import io.omnitracing.observation.ai.enums.DiagnosisLifecycleStatus;
import io.omnitracing.observation.ai.enums.DiagnosisDecisionEnum;
import io.omnitracing.observation.ai.enums.SkipReasonCode;
import io.omnitracing.observation.ai.facade.dto.IncidentAnalysisDTO;
import io.omnitracing.observation.ai.service.*;
import io.omnitracing.observation.ai.utils.AssertUtils;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * 决策引擎默认实现:按复用检查、规则匹配、兜底顺序输出 {@link DiagnosisDecision}。
 *
 * <p><b>本类不写 {@code diagnosis_decision_record}</b> — 由模块 C 主链路在主事务内统一落库,
 * 保证决策记录与 alert_record / session 共回滚。</p>
 *
 * <p>责任链 {@code RuleFilterHandler} 调用本类后,将返回值写入
 * {@code AnalysisContext.decision} 强类型字段,后续 {@code SessionHandler} 据此决定
 * 是否创建会话({@link DiagnosisDecision#shouldTrigger()} / {@link DiagnosisDecision#isReuse()})。</p>
 *
 * @since M1.4 (Story 135358488 模块 D)
 */
@Slf4j
@Service
public class DiagnosisDecisionServiceImpl implements DiagnosisDecisionService {

    @Resource
    private AiIncidentAnalysisRecordService aiIncidentAnalysisRecordService;
    @Resource
    private DiagnosisPolicyService policyService;
    @Resource
    private ConditionEvaluator evaluator;

    @Override
    public DiagnosisDecision decide(IncidentAnalysisDTO incidentAnalysisDTO) {
        AssertUtils.notNull(incidentAnalysisDTO, "incidentAnalysisDTO is null");
        String incidentId = incidentAnalysisDTO.getIncidentId();
        AssertUtils.notNull(incidentId, "incidentId is null");

        List<AiIncidentAnalysisRecord> records = aiIncidentAnalysisRecordService.listByIncidentId(incidentId);
        if (CollectionUtils.isNotEmpty(records)) {
            Optional<AiIncidentAnalysisRecord> reusable = records.stream()
                    .filter(Objects::nonNull)
                    .filter(record -> DiagnosisLifecycleStatus.isReusableStatus(record.getAiAnalysisStatus()))
                    .filter(record -> StringUtils.isNotBlank(record.getAiConversationId()))
                    .findFirst();
            if (reusable.isPresent()) {
                AiIncidentAnalysisRecord record = reusable.get();
                return DiagnosisDecision.builder()
                        .decision(DiagnosisDecisionEnum.REUSE)
                        .linkedSessionId(record.getAiConversationId())
                        .skipReasonCode(SkipReasonCode.DUPLICATE)
                        .skipReasonDesc("reuse existing analysis, incidentId=" + incidentId
                                + ", aiConversationId=" + record.getAiConversationId()
                                + ", status=" + record.getAiAnalysisStatus())
                        .build();
            }
        }

        // 5. DB 规则匹配(已按 priority 升序)
        List<DiagnosisPolicy> rules = policyService.findEnabledRules();
        if (rules != null && !rules.isEmpty()) {
            for (DiagnosisPolicy rule : rules) {
                if (rule == null) {
                    continue;
                }
                if (!evaluator.matches(rule.getConditionGroup(), incidentAnalysisDTO)) {
                    continue;
                }
                String action = rule.getAction() == null ? "" : rule.getAction().trim().toLowerCase();
                switch (action) {
                    case "skip":
                        return DiagnosisDecision.builder()
                                .decision(DiagnosisDecisionEnum.IGNORE)
                                .hitRuleId(rule.getId())
                                .skipReasonCode(SkipReasonCode.RULE_HIT_SKIP)
                                .skipReasonDesc("rule#" + rule.getId() + " action=skip")
                                .build();
                    case "proceed":
                        return DiagnosisDecision.builder()
                                .decision(DiagnosisDecisionEnum.TRIGGER)
                                .hitRuleId(rule.getId())
                                .build();
                    default:
                        log.warn("[diagnosis-decision] unknown action='{}' on rule#{}, skip",
                                rule.getAction(), rule.getId());
                        // 未知 action 视为未命中,继续遍历下一条规则
                }
            }
        }

        // 6. 兜底
        return ignore(SkipReasonCode.NO_RULE_MATCH, "no rule matched, default ignore");
    }

    private static DiagnosisDecision ignore(SkipReasonCode code, String desc) {
        return DiagnosisDecision.builder()
                .decision(DiagnosisDecisionEnum.IGNORE)
                .skipReasonCode(code)
                .skipReasonDesc(desc)
                .build();
    }


}
