package io.omnitracing.observation.observequeryservice.tool.atomic;

import io.omnitracing.observation.core.model.trace.TraceBriefInfo;
import io.omnitracing.observation.core.model.trace.TraceDetail;
import io.omnitracing.observation.core.model.trace.TraceQueryResult;
import io.omnitracing.observation.observequeryservice.model.trace.TraceListQueryRequest;
import io.omnitracing.observation.observequeryservice.service.TraceService;
import io.omnitracing.observation.observequeryservice.tool.support.QuerySafetyValidator;
import io.omnitracing.observation.observequeryservice.tool.support.TimeRangeParser;
import io.omnitracing.observation.observequeryservice.tool.support.TraceAnalyzer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TraceToolsTest {

    @Mock
    private TraceService traceService;

    @Spy
    private TraceAnalyzer traceAnalyzer = new TraceAnalyzer();

    @Spy
    private TimeRangeParser timeRangeParser = new TimeRangeParser();

    @Spy
    private QuerySafetyValidator querySafetyValidator = new QuerySafetyValidator();

    @InjectMocks
    private TraceTools traceTools;

    @Test
    @DisplayName("缺少必要限定参数 serviceName 时，直接拦截并返回 REJECTED Markdown 卡片")
    void queryTraceList_rejectEmptyService() {
        String md = traceTools.queryTraceList("", "prod", "30m", null, null, true, 10);

        assertNotNull(md);
        assertTrue(md.contains("[REJECTED]"));
        assertTrue(md.contains("serviceName"));
        assertTrue(md.contains("💡 **修正建议**"));
        verifyNoInteractions(traceService);
    }

    @Test
    @DisplayName("时间跨度超限（超过 2 小时）时，直接拦截不发向下游并返回 Markdown")
    void queryTraceList_rejectOversizedDuration() {
        String md = traceTools.queryTraceList("order-svc", "prod", "4h", null, null, true, 10);

        assertNotNull(md);
        assertTrue(md.contains("[REJECTED]"));
        assertTrue(md.contains("2 小时"));
        verifyNoInteractions(traceService);
    }

    @Test
    @DisplayName("合法参数查询 trace 列表成功返回 GFM 表格 Markdown")
    void queryTraceList_success() {
        LinkedHashMap<String, TraceBriefInfo> traces = new LinkedHashMap<>();
        traces.put("t-1", TraceBriefInfo.builder()
                .traceId("t-1")
                .api("createOrder")
                .duration(50000L)
                .startTime(1700000000000L)
                .success(true)
                .build());
        TraceQueryResult result = new TraceQueryResult(traces, "cursor-123");
        when(traceService.queryTraceList(any())).thenReturn(result);

        String md = traceTools.queryTraceList("order-svc", "prod", "30m", null, null, true, 10);

        assertNotNull(md);
        assertTrue(md.contains("[SUCCESS]"));
        assertTrue(md.contains("| 序号 | Trace ID |"));
        assertTrue(md.contains("`t-1`"));
        assertTrue(md.contains("🟢 正常"));
        assertTrue(md.contains("50.00ms"));
        assertTrue(md.contains("createOrder"));
        assertTrue(md.contains("cursor-123"));
        verify(traceService, times(1)).queryTraceList(any());
    }

    @Test
    @DisplayName("根据 traceId 获取详情并完成智能诊断摘要提炼并返回 Markdown")
    void getTraceDetailSummary_success() {
        TraceDetail traceDetail = TraceDetail.builder()
                .traceID("t-100")
                .spans(Collections.singletonList(
                        Map.of("spanID", "s-1", "serviceName", "order-svc", "operationName", "createOrder", "duration", 50000L)
                ))
                .build();

        when(traceService.queryTraceDetail("t-100")).thenReturn(traceDetail);

        String md = traceTools.getTraceDetailSummary("t-100");

        assertNotNull(md);
        assertTrue(md.contains("[SUCCESS]"));
        assertTrue(md.contains("t-100"));
        assertTrue(md.contains("链路总耗时"));
        assertTrue(md.contains("Top 慢调用"));
        assertTrue(md.contains("createOrder"));
    }

    @Test
    @DisplayName("携带自定义 tags 时，正确封装到 TraceListQueryRequest 的 tagFilters 中进行精准接口过滤")
    void queryTraceList_withCustomTags() {
        LinkedHashMap<String, TraceBriefInfo> traces = new LinkedHashMap<>();
        traces.put("t-2", TraceBriefInfo.builder()
                .traceId("t-2")
                .api("/api/v1/order")
                .duration(30000L)
                .startTime(1700000000000L)
                .success(false)
                .build());
        TraceQueryResult result = new TraceQueryResult(traces, null);
        when(traceService.queryTraceList(any())).thenReturn(result);

        Map<String, String> tags = new HashMap<>();
        tags.put("http_route", "/api/v1/order");
        tags.put("dubbo_interface", "io.omnitracing.demo.OrderService");
        tags.put("dubbo_method", "create");

        String md = traceTools.queryTraceList("order-svc", "prod", tags, "30m", null, null, true, 10);

        assertNotNull(md);
        assertTrue(md.contains("[SUCCESS]"));
        assertTrue(md.contains("🔴 异常"));
        assertTrue(md.contains("/api/v1/order"));

        ArgumentCaptor<TraceListQueryRequest> captor = ArgumentCaptor.forClass(TraceListQueryRequest.class);
        verify(traceService, times(1)).queryTraceList(captor.capture());

        TraceListQueryRequest request = captor.getValue();
        assertNotNull(request.getTags());
        // error: true + 3 custom tags = 4 tag filters
        assertEquals(4, request.getTags().size());

        // 验证时间戳为毫秒单位
        assertTrue(request.getStartTime() > 1_000_000_000_000L);
        assertTrue(request.getEndTime() > 1_000_000_000_000L);

        Map<String, String> tagMap = new HashMap<>();
        for (TraceListQueryRequest.TagFilter tf : request.getTags()) {
            tagMap.put(tf.getName(), tf.getValues().get(0));
        }

        assertEquals("true", tagMap.get("error"));
        assertEquals("/api/v1/order", tagMap.get("http_route"));
        assertEquals("io.omnitracing.demo.OrderService", tagMap.get("dubbo_interface"));
        assertEquals("create", tagMap.get("dubbo_method"));
    }
}
