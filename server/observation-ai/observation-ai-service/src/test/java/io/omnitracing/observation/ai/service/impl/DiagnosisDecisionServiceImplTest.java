package io.omnitracing.observation.ai.service.impl;

import io.omnitracing.observation.ai.dto.decision.ConditionGroup;
import io.omnitracing.observation.ai.dto.decision.DiagnosisDecision;
import io.omnitracing.observation.ai.dto.decision.DiagnosisPolicy;
import io.omnitracing.observation.ai.dto.decision.LogicOp;
import io.omnitracing.observation.ai.entity.AiIncidentAnalysisRecord;
import io.omnitracing.observation.ai.enums.AnalysisStatusEnum;
import io.omnitracing.observation.ai.enums.DiagnosisDecisionEnum;
import io.omnitracing.observation.ai.facade.dto.IncidentAnalysisDTO;
import io.omnitracing.observation.ai.service.AiIncidentAnalysisRecordService;
import io.omnitracing.observation.ai.service.ConditionEvaluator;
import io.omnitracing.observation.ai.service.DiagnosisPolicyService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DiagnosisDecisionServiceImplTest {

    private AiIncidentAnalysisRecordService recordService;
    private DiagnosisPolicyService policyService;
    private ConditionEvaluator evaluator;
    private DiagnosisDecisionServiceImpl service;

    @BeforeEach
    void setUp() {
        recordService = mock(AiIncidentAnalysisRecordService.class);
        policyService = mock(DiagnosisPolicyService.class);
        evaluator = mock(ConditionEvaluator.class);
        service = new DiagnosisDecisionServiceImpl();
        ReflectionTestUtils.setField(service, "aiIncidentAnalysisRecordService", recordService);
        ReflectionTestUtils.setField(service, "policyService", policyService);
        ReflectionTestUtils.setField(service, "evaluator", evaluator);
    }

    @Test
    void decideReusesOnlyReusableLifecycleStatuses() {
        IncidentAnalysisDTO incident = incident();
        AiIncidentAnalysisRecord missingConversationId =
                record(AnalysisStatusEnum.DONE.getCode());
        missingConversationId.setAiConversationId(null);
        when(recordService.listByIncidentId(incident.getIncidentId()))
                .thenReturn(Arrays.asList(
                        record(AnalysisStatusEnum.CANCELLED.getCode()),
                        record(AnalysisStatusEnum.SKIPPED.getCode()),
                        record(AnalysisStatusEnum.DEGRADED.getCode()),
                        record(null),
                        record("UNKNOWN"),
                        missingConversationId));
        when(policyService.findEnabledRules()).thenReturn(Collections.singletonList(proceedRule()));
        when(evaluator.matches(any(), any(IncidentAnalysisDTO.class))).thenReturn(true);

        DiagnosisDecision decision = service.decide(incident);

        assertEquals(DiagnosisDecisionEnum.TRIGGER, decision.getDecision());
        verify(policyService).findEnabledRules();
    }

    @Test
    void decideKeepsExistingReuseBeforeRuleLookup() {
        IncidentAnalysisDTO incident = incident();
        when(recordService.listByIncidentId(incident.getIncidentId()))
                .thenReturn(Collections.singletonList(record(AnalysisStatusEnum.DONE.getCode())));

        DiagnosisDecision decision = service.decide(incident);

        assertEquals(DiagnosisDecisionEnum.REUSE, decision.getDecision());
        verify(policyService, never()).findEnabledRules();
    }

    private IncidentAnalysisDTO incident() {
        IncidentAnalysisDTO incident = new IncidentAnalysisDTO();
        incident.setIncidentId("incident-001");
        return incident;
    }

    private AiIncidentAnalysisRecord record(String status) {
        AiIncidentAnalysisRecord record = new AiIncidentAnalysisRecord();
        record.setIncidentId("incident-001");
        record.setAiConversationId("conversation-" + String.valueOf(status));
        record.setAiAnalysisStatus(status);
        return record;
    }

    private DiagnosisPolicy proceedRule() {
        return DiagnosisPolicy.builder()
                .id(10L)
                .enabled(true)
                .priority(1)
                .action("proceed")
                .conditionGroup(ConditionGroup.builder()
                        .logicOp(LogicOp.AND)
                        .conditions(Collections.emptyList())
                        .build())
                .build();
    }
}
