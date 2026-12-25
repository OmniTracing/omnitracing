package io.omnitracing.observation.ai.service.impl;

import io.omnitracing.observation.ai.dto.decision.DiagnosisDecision;
import io.omnitracing.observation.ai.entity.DiagnosisDecisionRecordPO;
import io.omnitracing.observation.ai.enums.DiagnosisDecisionEnum;
import io.omnitracing.observation.ai.enums.SkipReasonCode;
import io.omnitracing.observation.ai.facade.dto.IncidentAnalysisDTO;
import io.omnitracing.observation.ai.mapper.DiagnosisDecisionRecordMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DiagnosisDecisionRecordServiceTest {

    private DiagnosisDecisionRecordMapper mapper;
    private DiagnosisDecisionRecordService service;

    @BeforeEach
    void setUp() {
        mapper = mock(DiagnosisDecisionRecordMapper.class);
        service = new DiagnosisDecisionRecordService();
        ReflectionTestUtils.setField(service, "decisionRecordMapper", mapper);
    }

    @Test
    void savesCompleteReuseAuditSnapshot() {
        when(mapper.insert(any())).thenReturn(1);
        IncidentAnalysisDTO incident = IncidentAnalysisDTO.builder()
                .incidentId("incident-001")
                .build();
        DiagnosisDecision decision = DiagnosisDecision.builder()
                .decision(DiagnosisDecisionEnum.REUSE)
                .hitRuleId(12L)
                .skipReasonCode(SkipReasonCode.DUPLICATE)
                .skipReasonDesc("reuse existing analysis")
                .linkedSessionId("conversation-001")
                .build();

        service.saveDecision(incident, decision);

        ArgumentCaptor<DiagnosisDecisionRecordPO> captor =
                ArgumentCaptor.forClass(DiagnosisDecisionRecordPO.class);
        verify(mapper).insert(captor.capture());
        DiagnosisDecisionRecordPO saved = captor.getValue();
        assertEquals("incident-001", saved.getIncidentId());
        assertEquals("REUSE", saved.getDecision());
        assertEquals(12L, saved.getHitRuleId());
        assertEquals("DUPLICATE", saved.getSkipReasonCode());
        assertEquals("reuse existing analysis", saved.getSkipReasonDesc());
        assertEquals("conversation-001", saved.getLinkedConversationId());
        assertNotNull(saved.getAlertEventId());
        assertNotNull(saved.getCreatedAt());
    }
}
