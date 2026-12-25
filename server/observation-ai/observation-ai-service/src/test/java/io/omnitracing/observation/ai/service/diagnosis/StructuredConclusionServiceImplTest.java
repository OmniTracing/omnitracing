package io.omnitracing.observation.ai.service.diagnosis;

import io.omnitracing.common.base.exception.BusinessException;
import io.omnitracing.observation.ai.config.DiagnosisAppConfig;
import io.omnitracing.observation.ai.entity.AiIncidentAnalysisRecord;
import io.omnitracing.observation.ai.enums.AnalysisStatusEnum;
import io.omnitracing.observation.ai.service.AiIncidentAnalysisRecordService;
import io.omnitracing.observation.ai.service.diagnosis.client.DiagnosisWorkflowClient;
import io.omnitracing.observation.ai.service.diagnosis.client.DifyWorkflowException;
import io.omnitracing.observation.ai.service.impl.StructuredConclusionServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class StructuredConclusionServiceImplTest {

    private static final String CONVERSATION_ID = "conv-uuid-1";
    private static final String INCIDENT_ID = "inc-001";
    private static final String OPERATOR = "testuser";
    private static final String SUMMARY = "CPU 100% on host-1";
    private static final String WORKFLOW_RESULT = "{\"conclusion\":\"oom\"}";

    private DiagnosisAppConfig config;
    private DiagnosisWorkflowClient workflowClient;
    private AiIncidentAnalysisRecordService recordService;
    private Executor workflowExecutor;
    private StructuredConclusionServiceImpl service;

    @BeforeEach
    void setUp() {
        config = mock(DiagnosisAppConfig.class);
        workflowClient = mock(DiagnosisWorkflowClient.class);
        recordService = mock(AiIncidentAnalysisRecordService.class);
        workflowExecutor = mock(Executor.class);
        service = createService(workflowExecutor);
    }

    @Test
    void triggerAsync_workflowDisabledDoesNotSubmit() {
        when(config.isWorkflowEnabled()).thenReturn(false);

        service.triggerAsync(CONVERSATION_ID);

        verify(workflowExecutor, never()).execute(any());
        verify(recordService, never()).getByAiSessionId(anyString());
    }

    @Test
    void triggerAsync_submitsBestEffortTaskThatReloadsAndSavesResult() {
        when(config.isWorkflowEnabled()).thenReturn(true);
        when(recordService.getByAiSessionId(CONVERSATION_ID)).thenReturn(doneRecord());
        when(workflowClient.runFullReport(SUMMARY)).thenReturn(WORKFLOW_RESULT);
        when(recordService.saveWorkflowResult(CONVERSATION_ID, WORKFLOW_RESULT)).thenReturn(1);

        service.triggerAsync(CONVERSATION_ID);

        ArgumentCaptor<Runnable> task = ArgumentCaptor.forClass(Runnable.class);
        verify(workflowExecutor).execute(task.capture());
        verify(recordService, never()).getByAiSessionId(anyString());

        task.getValue().run();

        verify(recordService).getByAiSessionId(CONVERSATION_ID);
        verify(workflowClient).runFullReport(SUMMARY);
        verify(recordService).saveWorkflowResult(CONVERSATION_ID, WORKFLOW_RESULT);
    }

    @Test
    void triggerAsync_executorRejectionDoesNotFailMainPath() {
        when(config.isWorkflowEnabled()).thenReturn(true);
        org.mockito.Mockito.doThrow(new RejectedExecutionException("queue full"))
                .when(workflowExecutor).execute(any());

        assertDoesNotThrow(() -> service.triggerAsync(CONVERSATION_ID));

        verify(workflowClient, never()).runFullReport(anyString());
    }

    @Test
    void triggerAsync_workflowFailureDoesNotEscapeTask() {
        service = createService(Runnable::run);
        when(config.isWorkflowEnabled()).thenReturn(true);
        when(recordService.getByAiSessionId(CONVERSATION_ID)).thenReturn(doneRecord());
        when(workflowClient.runFullReport(SUMMARY))
                .thenThrow(new DifyWorkflowException("workflow failed"));

        assertDoesNotThrow(() -> service.triggerAsync(CONVERSATION_ID));

        verify(recordService, never()).saveWorkflowResult(anyString(), anyString());
    }

    @Test
    void triggerAsync_existingResultSkipsWorkflowCall() {
        service = createService(Runnable::run);
        AiIncidentAnalysisRecord record = doneRecord();
        record.setSimplificationSummary(WORKFLOW_RESULT);
        when(config.isWorkflowEnabled()).thenReturn(true);
        when(recordService.getByAiSessionId(CONVERSATION_ID)).thenReturn(record);

        service.triggerAsync(CONVERSATION_ID);

        verify(workflowClient, never()).runFullReport(anyString());
    }

    @Test
    void generateManually_returnsPersistedWorkflowResult() {
        when(recordService.getByIncidentId(INCIDENT_ID)).thenReturn(doneRecord());
        when(workflowClient.runFullReport(SUMMARY, OPERATOR)).thenReturn(WORKFLOW_RESULT);
        when(recordService.saveWorkflowResult(CONVERSATION_ID, WORKFLOW_RESULT)).thenReturn(1);

        String result = service.generateManually(INCIDENT_ID, OPERATOR);

        assertEquals(WORKFLOW_RESULT, result);
        verify(workflowClient).runFullReport(SUMMARY, OPERATOR);
        verify(recordService).saveWorkflowResult(CONVERSATION_ID, WORKFLOW_RESULT);
    }

    @Test
    void generateManually_existingResultIsRejected() {
        AiIncidentAnalysisRecord record = doneRecord();
        record.setSimplificationSummary(WORKFLOW_RESULT);
        when(recordService.getByIncidentId(INCIDENT_ID)).thenReturn(record);

        assertThrows(BusinessException.class,
                () -> service.generateManually(INCIDENT_ID, OPERATOR));

        verify(workflowClient, never()).runFullReport(anyString(), anyString());
    }

    @Test
    void generateManually_casMissReturnsResultStoredByConcurrentCall() {
        when(recordService.getByIncidentId(INCIDENT_ID)).thenReturn(doneRecord());
        when(workflowClient.runFullReport(SUMMARY, OPERATOR)).thenReturn(WORKFLOW_RESULT);
        when(recordService.saveWorkflowResult(CONVERSATION_ID, WORKFLOW_RESULT)).thenReturn(0);
        AiIncidentAnalysisRecord latest = doneRecord();
        latest.setSimplificationSummary("{\"conclusion\":\"concurrent\"}");
        when(recordService.getByAiSessionId(CONVERSATION_ID)).thenReturn(latest);

        String result = service.generateManually(INCIDENT_ID, OPERATOR);

        assertEquals("{\"conclusion\":\"concurrent\"}", result);
    }

    @Test
    void generateManually_casMissWithoutStoredResultThrowsBusinessException() {
        when(recordService.getByIncidentId(INCIDENT_ID)).thenReturn(doneRecord());
        when(workflowClient.runFullReport(SUMMARY, OPERATOR)).thenReturn(WORKFLOW_RESULT);
        when(recordService.saveWorkflowResult(CONVERSATION_ID, WORKFLOW_RESULT)).thenReturn(0);
        when(recordService.getByAiSessionId(CONVERSATION_ID)).thenReturn(null);

        BusinessException exception = assertThrows(BusinessException.class,
                () -> service.generateManually(INCIDENT_ID, OPERATOR));

        assertEquals("WORKFLOW_RESULT_SAVE_FAILED", exception.getCode());
    }

    @Test
    void generateManually_workflowFailurePropagatesToCaller() {
        when(recordService.getByIncidentId(INCIDENT_ID)).thenReturn(doneRecord());
        when(workflowClient.runFullReport(SUMMARY, OPERATOR))
                .thenThrow(new DifyWorkflowException("workflow failed"));

        assertThrows(DifyWorkflowException.class,
                () -> service.generateManually(INCIDENT_ID, OPERATOR));

        verify(recordService, never()).saveWorkflowResult(anyString(), anyString());
    }

    private AiIncidentAnalysisRecord doneRecord() {
        AiIncidentAnalysisRecord record = new AiIncidentAnalysisRecord();
        record.setAiConversationId(CONVERSATION_ID);
        record.setIncidentId(INCIDENT_ID);
        record.setAiAnalysisStatus(AnalysisStatusEnum.DONE.getCode());
        record.setAnalysisSummary(SUMMARY);
        return record;
    }

    private StructuredConclusionServiceImpl createService(Executor executor) {
        StructuredConclusionServiceImpl target = new StructuredConclusionServiceImpl();
        ReflectionTestUtils.setField(target, "config", config);
        ReflectionTestUtils.setField(target, "workflowClient", workflowClient);
        ReflectionTestUtils.setField(target, "recordService", recordService);
        ReflectionTestUtils.setField(target, "workflowExecutor", executor);
        return target;
    }
}
