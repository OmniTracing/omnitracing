package io.omnitracing.observation.core.web.controller;

import io.omnitracing.observation.core.common.base.BaseResponse;
import io.omnitracing.observation.core.common.base.BusinessException;
import io.omnitracing.observation.core.model.trace.LLMConversationIdReq;
import io.omnitracing.observation.core.storage.trace.TraceStorage;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class QueryTraceDataControllerTest {

    @Test
    void queryLlmConversationIdsValidatesServiceNameAndTimeWindow() {
        QueryTraceDataController controller = new QueryTraceDataController();
        ReflectionTestUtils.setField(controller, "traceStorage", mock(TraceStorage.class));

        assertThrows(BusinessException.class, () -> controller.queryLlmConversationIds(new LLMConversationIdReq()));
        assertThrows(BusinessException.class, () -> controller.queryLlmConversationIds(
                LLMConversationIdReq.builder().serviceName("agent").startTime(200L).endTime(100L).build()));
    }

    @Test
    void queryLlmConversationIdsDelegatesToTraceStorage() {
        TraceStorage storage = mock(TraceStorage.class);
        LLMConversationIdReq req = LLMConversationIdReq.builder()
                .serviceName("ai-agent")
                .namespace("demo")
                .startTime(1000L)
                .endTime(2000L)
                .limit(10)
                .build();
        Map<String, Object> payload = Map.of("conversation_ids", List.of("conv-1", "conv-2"), "next_cursor", "");
        when(storage.queryLlmConversationIds(req)).thenReturn(payload);

        QueryTraceDataController controller = new QueryTraceDataController();
        ReflectionTestUtils.setField(controller, "traceStorage", storage);

        BaseResponse<Map<String, Object>> response = controller.queryLlmConversationIds(req);
        assertEquals("0", response.getCode());
        assertEquals(payload, response.getData());
        verify(storage).queryLlmConversationIds(req);
    }
}
