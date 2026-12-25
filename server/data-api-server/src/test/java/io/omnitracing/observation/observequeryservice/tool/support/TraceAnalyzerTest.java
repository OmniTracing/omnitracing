package io.omnitracing.observation.observequeryservice.tool.support;

import io.omnitracing.observation.core.model.trace.TraceDetail;
import io.omnitracing.observation.observequeryservice.tool.dto.trace.ErrorSpanInfo;
import io.omnitracing.observation.observequeryservice.tool.dto.trace.LoopingCallPattern;
import io.omnitracing.observation.observequeryservice.tool.dto.trace.SlowSpanInfo;
import io.omnitracing.observation.observequeryservice.tool.dto.trace.TraceSummary;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class TraceAnalyzerTest {

    private final TraceAnalyzer analyzer = new TraceAnalyzer();

    @Test
    @DisplayName("检测到大量重复微调用时，正确识别并输出 N+1 循环调用告警")
    void detectNPlusOneLoopingCalls() {
        // 构造模拟链路：包含 1 个根 Span (2000ms)，以及 50 次微小 DB insert 调用（每次 20ms，累计 1000ms，占总耗时 50%）
        Map<String, Object> traceData = new HashMap<>();
        List<Map<String, Object>> spans = new ArrayList<>();

        // Root span
        Map<String, Object> rootSpan = new HashMap<>();
        rootSpan.put("spanID", "root-1");
        rootSpan.put("operationName", "POST /api/order/create");
        rootSpan.put("serviceName", "order-service");
        rootSpan.put("duration", 2000000L); // 2000ms (in microseconds)
        spans.add(rootSpan);

        // 50 repeated insert spans
        for (int i = 0; i < 50; i++) {
            Map<String, Object> dbSpan = new HashMap<>();
            dbSpan.put("spanID", "span-db-" + i);
            dbSpan.put("parentSpanID", "root-1");
            dbSpan.put("operationName", "SQL: INSERT INTO t_order_item");
            dbSpan.put("serviceName", "mysql-client");
            dbSpan.put("duration", 20000L); // 20ms
            spans.add(dbSpan);
        }

        TraceDetail detail = TraceDetail.builder()
                .traceID("trace-test-123")
                .spans(spans)
                .build();

        TraceSummary summary = analyzer.analyze(detail);

        assertNotNull(summary);
        assertEquals("trace-test-123", summary.getTraceId());
        assertEquals(51, summary.getSpanCount());

        // 验证循环调用告警
        assertFalse(summary.getLoopingPatterns().isEmpty());
        LoopingCallPattern pattern = summary.getLoopingPatterns().get(0);
        assertEquals("mysql-client", pattern.getServiceName());
        assertEquals("SQL: INSERT INTO t_order_item", pattern.getOperationName());
        assertEquals(50, pattern.getCount());
        assertTrue(pattern.getTotalDurationMs() >= 1000.0);
        assertTrue(pattern.getWarning().contains("N+1") || pattern.getWarning().contains("循环调用"));

        // 验证总体诊断总结文字包含 N+1 提示
        assertTrue(summary.getSummaryText().contains("循环") || summary.getSummaryText().contains("N+1"));
    }

    @Test
    @DisplayName("存在错误 Span 时，准确定位并提取错误消息与影响接口")
    void extractErrorSpans() {
        Map<String, Object> traceData = new HashMap<>();
        List<Map<String, Object>> spans = new ArrayList<>();

        Map<String, Object> errorSpan = new HashMap<>();
        errorSpan.put("spanID", "span-err-1");
        errorSpan.put("operationName", "HTTP GET /payment/deduct");
        errorSpan.put("serviceName", "payment-service");
        errorSpan.put("duration", 300000L); // 300ms

        List<Map<String, Object>> tags = new ArrayList<>();
        Map<String, Object> errTag = new HashMap<>();
        errTag.put("key", "error");
        errTag.put("value", true);
        tags.add(errTag);

        Map<String, Object> msgTag = new HashMap<>();
        msgTag.put("key", "message");
        msgTag.put("value", "Connection refused: pay-gw:8080");
        tags.add(msgTag);

        errorSpan.put("tags", tags);
        spans.add(errorSpan);

        TraceDetail detail = TraceDetail.builder()
                .traceID("trace-err-456")
                .spans(spans)
                .build();

        TraceSummary summary = analyzer.analyze(detail);

        assertNotNull(summary);
        assertEquals(1, summary.getErrorSpans().size());
        ErrorSpanInfo errInfo = summary.getErrorSpans().get(0);
        assertEquals("payment-service", errInfo.getServiceName());
        assertEquals("HTTP GET /payment/deduct", errInfo.getOperationName());
        assertTrue(errInfo.getErrorMessage().contains("Connection refused"));
        assertTrue(summary.getSummaryText().contains("异常") || summary.getSummaryText().contains("错误"));
    }

    @Test
    @DisplayName("面向结构化 TraceDetail：解析 processes 字典提取微服务名、计算父子 Span 自身耗时与提取错误")
    void analyzeTraceDetailWithProcessesAndHierarchy() {
        // 构造对齐 observe-data-server 真实返回的 TraceDetail
        Map<String, Object> processes = new LinkedHashMap<>();
        processes.put("p1", Map.of("serviceName", "auth-service"));
        processes.put("p2", Map.of("serviceName", "musicchart-rpc"));

        List<Map<String, Object>> spans = new ArrayList<>();

        // 父 Span: musicchart-rpc 9524ms
        Map<String, Object> parentSpan = new HashMap<>();
        parentSpan.put("spanID", "e5bbbd06de42c262");
        parentSpan.put("operationName", "UserInfoFacade/getLoginUserInfo");
        parentSpan.put("processID", "p2");
        parentSpan.put("startTime", 1711234567890000L);
        parentSpan.put("duration", 9524000L); // 9524ms
        spans.add(parentSpan);

        // 子 Span: auth-service 7644ms (CHILD_OF e5bbbd06de42c262)
        Map<String, Object> childSpan = new HashMap<>();
        childSpan.put("spanID", "cab26ab3f9f676cb");
        childSpan.put("operationName", "UserService/checkToken4Norole");
        childSpan.put("processID", "p1");
        childSpan.put("startTime", 1711234568000000L);
        childSpan.put("duration", 7644000L); // 7644ms
        childSpan.put("references", List.of(Map.of(
                "refType", "CHILD_OF",
                "spanID", "e5bbbd06de42c262"
        )));
        childSpan.put("tags", List.of(
                Map.of("key", "error", "value", true),
                Map.of("key", "http.status_code", "value", 500),
                Map.of("key", "message", "value", "Database connection timeout")
        ));
        spans.add(childSpan);

        io.omnitracing.observation.core.model.trace.TraceDetail detail =
                io.omnitracing.observation.core.model.trace.TraceDetail.builder()
                        .traceID("001272c067566262d78a3aed78436b64")
                        .processes(processes)
                        .spans(spans)
                        .build();

        TraceSummary summary = analyzer.analyze(detail);

        assertNotNull(summary);
        assertEquals("001272c067566262d78a3aed78436b64", summary.getTraceId());
        assertEquals(2, summary.getSpanCount());
        assertEquals(2, summary.getServiceCount());

        // 验证微服务名称正确从 processes 字典解析，不出现 unknown
        assertTrue(summary.getServices().contains("auth-service"));
        assertTrue(summary.getServices().contains("musicchart-rpc"));
        assertFalse(summary.getServices().contains("unknown"));

        // 验证父子 Span 自身耗时 (Self-Time) 精准计算：
        // 子 Span (cab26ab3f9f676cb): selfTime = 7644ms
        // 父 Span (e5bbbd06de42c262): selfTime = 9524ms - 7644ms = 1880ms
        assertEquals(2, summary.getSlowSpans().size());
        SlowSpanInfo topSlow = summary.getSlowSpans().get(0); // 自身耗时最长的是 childSpan (7644ms)
        assertEquals("cab26ab3f9f676cb", topSlow.getSpanId());
        assertEquals("auth-service", topSlow.getServiceName());
        assertEquals(7644.0, topSlow.getSelfTimeMs(), 1.0);
        assertEquals(7644.0, topSlow.getDurationMs(), 1.0);

        SlowSpanInfo secondSlow = summary.getSlowSpans().get(1);
        assertEquals("e5bbbd06de42c262", secondSlow.getSpanId());
        assertEquals("musicchart-rpc", secondSlow.getServiceName());
        assertEquals(1880.0, secondSlow.getSelfTimeMs(), 1.0);
        assertEquals(9524.0, secondSlow.getDurationMs(), 1.0);

        // 验证错误 Span 正确提取与服务定位
        assertEquals(1, summary.getErrorSpans().size());
        ErrorSpanInfo err = summary.getErrorSpans().get(0);
        assertEquals("auth-service", err.getServiceName());
        assertEquals("UserService/checkToken4Norole", err.getOperationName());
        assertEquals("HTTP_500", err.getErrorType());
        assertEquals("Database connection timeout", err.getErrorMessage());

        // 诊断文本中包含真实服务名，不包含 unknown
        assertFalse(summary.getSummaryText().contains("unknown"));
        assertTrue(summary.getSummaryText().contains("auth-service"));
    }
}
