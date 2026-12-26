package io.omnitracing.observation.ai.handler;

import io.omnitracing.observation.ai.config.DiagnosisAppConfig;
import io.omnitracing.observation.ai.dto.decision.DiagnosisDecision;
import io.omnitracing.observation.ai.enums.DiagnosisDecisionEnum;
import io.omnitracing.observation.ai.facade.dto.IncidentAnalysisDTO;
import io.omnitracing.observation.ai.handler.context.AnalysisContext;
import io.omnitracing.observation.ai.service.DiagnosisDecisionService;
import io.omnitracing.observation.ai.service.impl.DiagnosisDecisionRecordService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RuleFilterHandlerTest {

    private DiagnosisDecisionService decisionService;
    private DiagnosisDecisionRecordService decisionRecordService;
    private DiagnosisAppConfig config;
    private RuleFilterHandler handler;

    @BeforeEach
    void setUp() {
        decisionService = mock(DiagnosisDecisionService.class);
        decisionRecordService = mock(DiagnosisDecisionRecordService.class);
        config = mock(DiagnosisAppConfig.class);
        handler = new RuleFilterHandler();
        ReflectionTestUtils.setField(handler, "decisionService", decisionService);
        ReflectionTestUtils.setField(handler, "decisionRecordService", decisionRecordService);
        ReflectionTestUtils.setField(handler, "diagnosisAppConfig", config);
        when(config.isEnabled()).thenReturn(true);
    }

    @Test
    void defersTriggerAuditUntilRateLimitDecisionIsFinal() {
        IncidentAnalysisDTO incident = incident();
        DiagnosisDecision decision = DiagnosisDecision.builder()
                .decision(DiagnosisDecisionEnum.TRIGGER)
                .build();
        when(decisionService.decide(incident)).thenReturn(decision);
        AnalysisContext context = AnalysisContext.builder()
                .incidentAnalysisDTO(incident)
                .build();

        assertTrue(handler.doHandle(context));

        verify(decisionRecordService, never()).saveDecision(incident, decision);
    }

    @Test
    void immediatelyAuditsNonTriggerDecision() {
        IncidentAnalysisDTO incident = incident();
        DiagnosisDecision decision = DiagnosisDecision.builder()
                .decision(DiagnosisDecisionEnum.IGNORE)
                .build();
        when(decisionService.decide(incident)).thenReturn(decision);
        AnalysisContext context = AnalysisContext.builder()
                .incidentAnalysisDTO(incident)
                .build();

        assertFalse(handler.doHandle(context));

        verify(decisionRecordService).saveDecision(incident, decision);
    }

    @Test
    void shortCircuitsAndAuditsReuseDecisionWithoutTriggeringDuplicateRun() {
        IncidentAnalysisDTO incident = incident();
        DiagnosisDecision decision = DiagnosisDecision.builder()
                .decision(DiagnosisDecisionEnum.REUSE)
                .linkedSessionId("existing-conv-123")
                .build();
        when(decisionService.decide(incident)).thenReturn(decision);
        AnalysisContext context = AnalysisContext.builder()
                .incidentAnalysisDTO(incident)
                .build();

        assertFalse(handler.doHandle(context));

        verify(decisionRecordService).saveDecision(incident, decision);
        org.junit.jupiter.api.Assertions.assertEquals("existing-conv-123", context.getAiConversationId());
    }

    private IncidentAnalysisDTO incident() {
        return IncidentAnalysisDTO.builder()
                .incidentId("incident-001")
                .build();
    }
}
