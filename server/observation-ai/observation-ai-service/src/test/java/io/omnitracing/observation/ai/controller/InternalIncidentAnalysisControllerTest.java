package io.omnitracing.observation.ai.controller;

import io.omnitracing.common.base.exception.BusinessException;
import io.omnitracing.common.base.response.BaseResponse;
import io.omnitracing.observation.ai.entity.AiIncidentAnalysisRecord;
import io.omnitracing.observation.ai.facade.dto.req.AnalysisSummaryReqDTO;
import io.omnitracing.observation.ai.facade.dto.req.BatchAnalysisSummaryReqDTO;
import io.omnitracing.observation.ai.facade.dto.req.IncidentAnalysisSubmitReqDTO;
import io.omnitracing.observation.ai.facade.dto.resp.AnalysisSummaryRespDTO;
import io.omnitracing.observation.ai.facade.dto.resp.BatchAnalysisSummaryRespDTO;
import io.omnitracing.observation.ai.facade.dto.resp.IncidentAnalysisSubmitRespDTO;
import io.omnitracing.observation.ai.service.AiIncidentAnalysisRecordService;
import io.omnitracing.observation.ai.service.impl.IncidentAnalysisAsyncService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

/**
 * Pins {@link InternalIncidentAnalysisController} to the semantics of the Dubbo facades it
 * replaces ({@code IncidentAnalysisFacadeImpl}, {@code AnalysisSummaryFacadeImpl}).
 */
class InternalIncidentAnalysisControllerTest {

    private IncidentAnalysisAsyncService asyncService;
    private AiIncidentAnalysisRecordService recordService;
    private InternalIncidentAnalysisController controller;

    @BeforeEach
    void setUp() {
        asyncService = mock(IncidentAnalysisAsyncService.class);
        recordService = mock(AiIncidentAnalysisRecordService.class);
        controller = new InternalIncidentAnalysisController();
        ReflectionTestUtils.setField(controller, "incidentAnalysisAsyncService", asyncService);
        ReflectionTestUtils.setField(controller, "aiIncidentAnalysisRecordService", recordService);
    }

    // ---------------------------------------------------------------- submit

    @Test
    void submitStartsAnalysisWithUsernameFromBody() {
        when(asyncService.processSubmit("inc-1", "alice")).thenReturn(42L);
        IncidentAnalysisSubmitReqDTO req = new IncidentAnalysisSubmitReqDTO();
        req.setIncidentId("inc-1");
        req.setUsername("alice");

        BaseResponse<IncidentAnalysisSubmitRespDTO> resp = controller.submit(req);

        assertEquals(42L, resp.getData().getSessionId());
        // Must start a new analysis, not push an existing report into a session.
        verify(asyncService).processSubmit("inc-1", "alice");
        verify(asyncService, never()).submitAnalysisSummaryToSession(any(), any(), any());
    }

    @Test
    void submitRejectsMissingUsername() {
        IncidentAnalysisSubmitReqDTO req = new IncidentAnalysisSubmitReqDTO();
        req.setIncidentId("inc-1");
        assertThrows(BusinessException.class, () -> controller.submit(req));
        verifyNoInteractions(asyncService);
    }

    @Test
    void submitRejectsMissingIncidentId() {
        IncidentAnalysisSubmitReqDTO req = new IncidentAnalysisSubmitReqDTO();
        req.setUsername("alice");
        assertThrows(BusinessException.class, () -> controller.submit(req));
    }

    // ---------------------------------------------------------------- summary

    @Test
    void summaryReturnsBothSummaryFields() {
        AiIncidentAnalysisRecord record = new AiIncidentAnalysisRecord();
        record.setAnalysisSummary("full");
        record.setSimplificationSummary("short");
        when(recordService.getByIncidentId("inc-1")).thenReturn(record);

        AnalysisSummaryReqDTO req = new AnalysisSummaryReqDTO();
        req.setIncidentId("inc-1");
        AnalysisSummaryRespDTO data = controller.summary(req).getData();

        assertEquals("full", data.getSummary());
        assertEquals("short", data.getSimplificationSummary());
    }

    @Test
    void summaryWithoutRecordIsSuccessWithNulls() {
        // Original contract: "not diagnosed" is a normal answer, not an error.
        when(recordService.getByIncidentId("inc-x")).thenReturn(null);
        AnalysisSummaryReqDTO req = new AnalysisSummaryReqDTO();
        req.setIncidentId("inc-x");

        BaseResponse<AnalysisSummaryRespDTO> resp = controller.summary(req);

        assertEquals("200", resp.getCode());
        assertNull(resp.getData().getSummary());
        assertNull(resp.getData().getSimplificationSummary());
    }

    // ---------------------------------------------------------------- batch

    @Test
    void batchReportsEveryRequestedIdExactlyOnce() {
        when(recordService.findDiagnosedIncidentIds(anyList()))
                .thenReturn(new HashSet<>(Collections.singletonList("a")));
        BatchAnalysisSummaryReqDTO req = new BatchAnalysisSummaryReqDTO();
        req.setIncidentIds(Arrays.asList("a", "b"));

        BatchAnalysisSummaryRespDTO data = controller.batchSummary(req).getData();

        assertEquals(2, data.getResult().size());
        assertTrue(data.getResult().get("a"));
        assertFalse(data.getResult().get("b"));
    }

    @Test
    void batchWithEmptyListSkipsDatabase() {
        BatchAnalysisSummaryReqDTO req = new BatchAnalysisSummaryReqDTO();
        req.setIncidentIds(Collections.emptyList());

        BatchAnalysisSummaryRespDTO data = controller.batchSummary(req).getData();

        assertTrue(data.getResult().isEmpty());
        verifyNoInteractions(recordService);
    }

    @Test
    void batchRejectsNullList() {
        assertThrows(BusinessException.class, () -> controller.batchSummary(new BatchAnalysisSummaryReqDTO()));
    }
}
