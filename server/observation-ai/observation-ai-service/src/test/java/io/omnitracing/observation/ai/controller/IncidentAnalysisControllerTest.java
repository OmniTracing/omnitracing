package io.omnitracing.observation.ai.controller;

import io.omnitracing.common.base.response.BaseResponse;
import io.omnitracing.observation.ai.service.impl.IncidentAnalysisAsyncService;
import io.omnitracing.observation.ai.service.AiIncidentAnalysisRecordService;
import io.omnitracing.observation.ai.service.StructuredConclusionService;
import io.omnitracing.observation.ai.utils.LoginUtils;
import io.omnitracing.observation.ai.vo.WorkflowRetriggerResultVO;
import io.omnitracing.observation.ai.vo.req.WorkflowRetriggerReqVO;
import io.omnitracing.observation.ai.vo.resp.UserInfo;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Focused unit tests for {@link IncidentAnalysisController} retrigger endpoint.
 *
 * @since M2.2
 */
class IncidentAnalysisControllerTest {

    private static final String INCIDENT_ID = "inc-001";
    private static final String OPERATOR = "testuser";
    private static final String WORKFLOW_RESULT = "{\"conclusion\":\"oom\"}";

    private IncidentAnalysisAsyncService incidentAnalysisAsyncService;
    private AiIncidentAnalysisRecordService analysisRecordService;
    private StructuredConclusionService structuredConclusionService;
    private IncidentAnalysisController controller;

    @BeforeEach
    void setUp() {
        incidentAnalysisAsyncService = mock(IncidentAnalysisAsyncService.class);
        analysisRecordService = mock(AiIncidentAnalysisRecordService.class);
        structuredConclusionService = mock(StructuredConclusionService.class);

        controller = new IncidentAnalysisController();
        ReflectionTestUtils.setField(controller, "incidentAnalysisAsyncService", incidentAnalysisAsyncService);
        ReflectionTestUtils.setField(controller, "analysisRecordService", analysisRecordService);
        ReflectionTestUtils.setField(controller, "structuredConclusionService", structuredConclusionService);

        UserInfo userInfo = new UserInfo();
        userInfo.setLoginName(OPERATOR);
        LoginUtils.setLoginUser(userInfo);
    }

    @AfterEach
    void tearDown() {
        LoginUtils.clear();
    }

    @Test
    void retrigger_validRequestCallsWorkflowSynchronouslyAndReturnsResult() {
        WorkflowRetriggerReqVO req = new WorkflowRetriggerReqVO();
        req.setIncidentId(INCIDENT_ID);
        when(structuredConclusionService.generateManually(eq(INCIDENT_ID), eq(OPERATOR)))
                .thenReturn(WORKFLOW_RESULT);

        BaseResponse<WorkflowRetriggerResultVO> response = controller.retriggerWorkflow(req);

        assertNotNull(response);
        assertNotNull(response.getData());
        assertEquals(WORKFLOW_RESULT, response.getData().getWorkflowResult());
        verify(structuredConclusionService).generateManually(INCIDENT_ID, OPERATOR);
    }

    @Test
    void retrigger_blankIncidentId_throwsAndDoesNotCallService() {
        WorkflowRetriggerReqVO req = new WorkflowRetriggerReqVO();
        req.setIncidentId("  ");

        assertThrows(Exception.class, () -> controller.retriggerWorkflow(req));

        verify(structuredConclusionService, never()).generateManually(any(), any());
    }

    @Test
    void retrigger_nullRequest_throwsAndDoesNotCallService() {
        assertThrows(Exception.class, () -> controller.retriggerWorkflow(null));

        verify(structuredConclusionService, never()).generateManually(any(), any());
    }

    private static <T> T any() {
        return org.mockito.ArgumentMatchers.any();
    }
}
