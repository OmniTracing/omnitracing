package io.omnitracing.observation.ai.service.impl;

import io.omnitracing.observation.ai.dto.decision.DiagnosisDecision;
import io.omnitracing.observation.ai.entity.AiIncidentAnalysisRecord;
import io.omnitracing.observation.ai.facade.dto.IncidentAnalysisDTO;
import io.omnitracing.observation.ai.handler.context.AnalysisContext;
import io.omnitracing.observation.ai.service.AgentRuntimeService;
import io.omnitracing.observation.ai.service.AiIncidentAnalysisRecordService;
import io.omnitracing.observation.ai.service.DiagnosisSessionService;
import io.omnitracing.observation.ai.utils.AssertUtils;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.util.UUID;

/**
 * 会话与任务编排实现(M2 DDL 重构后:message_relation + incident_analysis_record 拆分)。
 *
 * @since M2.0 (Story 135358488 DDL 重构)
 */
@Slf4j
@Service
public class DiagnosisSessionServiceImpl implements DiagnosisSessionService {

    @Resource
    private AiIncidentAnalysisRecordService aiIncidentAnalysisRecordService;

    @Override
    public String createPublicInitial(AnalysisContext analysisContext) {
        DiagnosisDecision decision = analysisContext.getDecision();
        IncidentAnalysisDTO incidentAnalysisDTO = analysisContext.getIncidentAnalysisDTO();

        AssertUtils.isTrue(incidentAnalysisDTO != null &&
                StringUtils.isNotBlank(incidentAnalysisDTO.getIncidentId()), "incidentAnalysisDTO must not be null");
        AssertUtils.notNull(decision, "decision must not be null");

        String incidentId = incidentAnalysisDTO.getIncidentId();

        try {
            String aiConversationId = UUID.randomUUID().toString();
            Long hitRuleId = decision.getHitRuleId();
            aiIncidentAnalysisRecordService.createRecord(aiConversationId, incidentId, hitRuleId);
            return aiConversationId;
        } catch (DuplicateKeyException dup) {
            log.warn("public_initial duplicate, fallback to active session, incidentId={}", incidentId, dup);
            AiIncidentAnalysisRecord aiIncidentAnalysisRecord = aiIncidentAnalysisRecordService.getByIncidentId(incidentId);
            return aiIncidentAnalysisRecord.getAiConversationId();
        }
    }


}
