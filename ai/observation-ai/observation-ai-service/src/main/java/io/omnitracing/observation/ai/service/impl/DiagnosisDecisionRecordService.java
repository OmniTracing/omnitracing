package io.omnitracing.observation.ai.service.impl;

import io.omnitracing.observation.ai.dto.decision.DiagnosisDecision;
import io.omnitracing.observation.ai.entity.DiagnosisDecisionRecordPO;
import io.omnitracing.observation.ai.enums.DiagnosisDecisionEnum;
import io.omnitracing.observation.ai.facade.dto.IncidentAnalysisDTO;
import io.omnitracing.observation.ai.mapper.DiagnosisDecisionRecordMapper;
import io.omnitracing.observation.ai.utils.AssertUtils;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.util.Date;
import java.util.UUID;

/**
 * 诊断决策审计记录服务。
 */
@Service
public class DiagnosisDecisionRecordService {

    private static final int MAX_SKIP_REASON_DESC_LENGTH = 255;

    @Resource
    private DiagnosisDecisionRecordMapper decisionRecordMapper;

    /**
     * 保存最终诊断决策快照。
     */
    public void saveDecision(IncidentAnalysisDTO incident, DiagnosisDecision decision) {
        AssertUtils.notNull(incident, "incidentAnalysisDTO is null");
        AssertUtils.notNull(decision, "decision is null");

        DiagnosisDecisionRecordPO record = new DiagnosisDecisionRecordPO();
        record.setIncidentId(incident.getIncidentId());
        record.setAlertEventId(UUID.randomUUID().toString());
        record.setDecision(decision.getDecision() == null
                ? DiagnosisDecisionEnum.IGNORE.name()
                : decision.getDecision().name());
        record.setHitRuleId(decision.getHitRuleId());
        record.setSkipReasonCode(decision.getSkipReasonCode() == null
                ? null
                : decision.getSkipReasonCode().name());
        record.setSkipReasonDesc(truncate(decision.getSkipReasonDesc()));
        record.setLinkedConversationId(decision.getLinkedSessionId());
        record.setCreatedAt(new Date());

        AssertUtils.isTrue(decisionRecordMapper.insert(record) == 1,
                "diagnosis decision record save failed");
    }

    private String truncate(String value) {
        if (value == null || value.length() <= MAX_SKIP_REASON_DESC_LENGTH) {
            return value;
        }
        return value.substring(0, MAX_SKIP_REASON_DESC_LENGTH);
    }
}
