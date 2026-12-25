package io.omnitracing.observation.ai.service.impl;

import io.omnitracing.observation.ai.config.DiagnosisAppConfig;
import io.omnitracing.observation.ai.dto.decision.ConditionGroup;
import io.omnitracing.observation.ai.dto.decision.DiagnosisPolicy;
import io.omnitracing.observation.ai.dto.decision.DryRunResult;
import io.omnitracing.observation.ai.dto.decision.LogicOp;
import io.omnitracing.observation.ai.dto.decision.PolicyType;
import io.omnitracing.observation.ai.entity.AiIncidentAnalysisRecord;
import io.omnitracing.observation.ai.enums.AnalysisStatusEnum;
import io.omnitracing.observation.ai.enums.DiagnosisDecisionEnum;
import io.omnitracing.observation.ai.enums.SkipReasonCode;
import io.omnitracing.observation.ai.facade.dto.IncidentAnalysisDTO;
import io.omnitracing.observation.ai.service.AiIncidentAnalysisRecordService;
import io.omnitracing.observation.ai.service.ConditionEvaluator;
import io.omnitracing.observation.ai.service.DiagnosisPolicyService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Arrays;
import java.util.Collections;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DiagnosisDryRunServiceImplTest {

    private DiagnosisAppConfig appConfig;
    private AiIncidentAnalysisRecordService recordService;
    private DiagnosisPolicyService policyService;
    private ConditionEvaluator evaluator;
    private DiagnosisDryRunServiceImpl service;

    @BeforeEach
    void setUp() {
        appConfig = mock(DiagnosisAppConfig.class);
        recordService = mock(AiIncidentAnalysisRecordService.class);
        policyService = mock(DiagnosisPolicyService.class);
        evaluator = mock(ConditionEvaluator.class);
        service = new DiagnosisDryRunServiceImpl();
        ReflectionTestUtils.setField(service, "appConfig", appConfig);
        ReflectionTestUtils.setField(service, "recordService", recordService);
        ReflectionTestUtils.setField(service, "policyService", policyService);
        ReflectionTestUtils.setField(service, "evaluator", evaluator);
    }

    @Test
    void dryRunEvaluatesTriggerRulesWithoutAdmissionStep() {
        IncidentAnalysisDTO incident = new IncidentAnalysisDTO();
        incident.setIncidentId("INC-001");
        DiagnosisPolicy rule = DiagnosisPolicy.builder()
                .id(10L)
                .policyType(PolicyType.TRIGGER_RULE)
                .enabled(true)
                .priority(1)
                .action("proceed")
                .conditionGroup(ConditionGroup.builder()
                        .logicOp(LogicOp.AND)
                        .conditions(Collections.emptyList())
                        .build())
                .build();
        AiIncidentAnalysisRecord cancelled = new AiIncidentAnalysisRecord();
        cancelled.setAiConversationId("conversation-cancelled");
        cancelled.setAiAnalysisStatus(AnalysisStatusEnum.CANCELLED.getCode());
        AiIncidentAnalysisRecord missingConversationId = new AiIncidentAnalysisRecord();
        missingConversationId.setAiAnalysisStatus(AnalysisStatusEnum.DONE.getCode());
        when(appConfig.isEnabled()).thenReturn(true);
        when(recordService.listByIncidentId(incident.getIncidentId()))
                .thenReturn(Arrays.asList(cancelled, missingConversationId));
        when(policyService.findEnabledRules()).thenReturn(Collections.singletonList(rule));
        when(evaluator.matches(any(), any(IncidentAnalysisDTO.class))).thenReturn(true);

        DryRunResult result = service.dryRun(incident);

        assertEquals(DiagnosisDecisionEnum.TRIGGER.name(), result.getDecision());
        assertEquals(Arrays.asList("switch", "activeSession", "rateLimit", "rule"),
                result.getTrace().stream()
                        .map(trace -> trace.getStep())
                        .collect(Collectors.toList()));
    }

    @Test
    void dryRunReturnsReuseWhenReusableRecordExists() {
        IncidentAnalysisDTO incident = new IncidentAnalysisDTO();
        incident.setIncidentId("INC-001");
        AiIncidentAnalysisRecord record = new AiIncidentAnalysisRecord();
        record.setIncidentId(incident.getIncidentId());
        record.setAiConversationId("conversation-001");
        record.setAiAnalysisStatus(AnalysisStatusEnum.DONE.getCode());
        when(appConfig.isEnabled()).thenReturn(true);
        when(recordService.listByIncidentId(incident.getIncidentId()))
                .thenReturn(Collections.singletonList(record));

        DryRunResult result = service.dryRun(incident);

        assertEquals(DiagnosisDecisionEnum.REUSE.name(), result.getDecision());
        assertEquals(SkipReasonCode.DUPLICATE.name(), result.getSkipReasonCode());
        assertEquals(Arrays.asList("switch", "activeSession"),
                result.getTrace().stream()
                        .map(trace -> trace.getStep())
                        .collect(Collectors.toList()));
        verify(policyService, never()).findEnabledRules();
    }
}
