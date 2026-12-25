package io.omnitracing.observation.core.web.controller;

import io.omnitracing.observation.core.service.LogSearchService;
import io.omnitracing.observation.core.service.StructuredLogQueryTranslator;
import io.omnitracing.observation.core.web.request.LogQueryRequest;
import io.omnitracing.observation.core.web.request.LogStructuredQueryRequest;
import io.omnitracing.observation.core.web.request.LogStructuredQueryRequest.FieldFilter;
import io.omnitracing.observation.core.web.request.LogStructuredQueryRequest.FilterGroup;
import io.omnitracing.observation.core.web.response.LogDataResp;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import reactor.core.publisher.Flux;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class LogSearchV2ControllerTest {

    @Test
    void translatorBuildsLogsQlFromStructuredFilters() {
        LogStructuredQueryRequest req = LogStructuredQueryRequest.builder()
                .serviceName("order-svc")
                .namespace("prod")
                .instanceId("pod-1")
                .filterGroup(FilterGroup.builder()
                        .logical("AND")
                        .filters(List.of(
                                FieldFilter.builder().field("severity").operator("IN").value(List.of("ERROR", "WARN")).build(),
                                FieldFilter.builder().field("status").operator("!=").value("200").build()
                        ))
                        .build())
                .query("_msg:\"timeout\"")
                .limit(20)
                .build();

        String ql = StructuredLogQueryTranslator.buildLogsQl(req);
        assertTrue(ql.contains("service.name:\"order-svc\""));
        assertTrue(ql.contains("service.namespace:\"prod\""));
        assertTrue(ql.contains("service.instance.id:\"pod-1\""));
        assertTrue(ql.contains("severity:in(\"ERROR\", \"WARN\")"));
        assertTrue(ql.contains("NOT status:\"200\""));
        assertTrue(ql.contains("_msg:\"timeout\""));
    }

    @Test
    void queryLogsDelegatesTranslatedRequestToLogSearchService() {
        LogSearchService service = mock(LogSearchService.class);
        LogDataResp sample = new LogDataResp();
        sample.setIdx(0L);
        sample.setLog(Map.of("_msg", "boom"));
        when(service.queryLogs(any(LogQueryRequest.class))).thenReturn(Flux.just(sample));

        LogSearchV2Controller controller = new LogSearchV2Controller(service);
        LogStructuredQueryRequest req = LogStructuredQueryRequest.builder()
                .serviceName("pay-svc")
                .namespace("demo")
                .start(1000L)
                .end(2000L)
                .limit(10)
                .build();

        List<LogDataResp> rows = controller.queryLogs(req).collectList().block();
        assertNotNull(rows);
        assertEquals(1, rows.size());

        ArgumentCaptor<LogQueryRequest> captor = ArgumentCaptor.forClass(LogQueryRequest.class);
        verify(service).queryLogs(captor.capture());
        assertEquals("service.name:\"pay-svc\" AND service.namespace:\"demo\"", captor.getValue().getQuery());
        assertEquals(10, captor.getValue().getLimit());
    }
}
