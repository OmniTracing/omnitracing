package io.omnitracing.observation.observequeryservice.tool.atomic;

import io.omnitracing.observation.core.model.log.LogDataResp;
import io.omnitracing.observation.observequeryservice.service.LogService;
import io.omnitracing.observation.observequeryservice.tool.support.LogQueryBuilder;
import io.omnitracing.observation.observequeryservice.tool.support.QuerySafetyValidator;
import io.omnitracing.observation.observequeryservice.tool.support.TimeRangeParser;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LogToolsTest {

    @Mock
    private LogService logService;

    @Spy
    private LogQueryBuilder logQueryBuilder = new LogQueryBuilder();

    @Spy
    private TimeRangeParser timeRangeParser = new TimeRangeParser();

    @Spy
    private QuerySafetyValidator querySafetyValidator = new QuerySafetyValidator();

    @InjectMocks
    private LogTools logTools;

    @Test
    @DisplayName("缺少必要限定参数 namespace 时，安全护栏予以拦截并返回 Markdown")
    void queryLogs_rejectEmptyNamespace() {
        String md = logTools.queryLogs("demo-svc", "", null, null, null, null, "ERROR", "15m", null, null, 20);

        assertNotNull(md);
        assertTrue(md.contains("[REJECTED]"));
        assertTrue(md.contains("namespace"));
        assertTrue(md.contains("💡 **修正建议**"));
        verifyNoInteractions(logService);
    }

    @Test
    @DisplayName("单次查询跨度超出 2 小时时，安全护栏予以拦截并返回 Markdown")
    void queryLogs_rejectOversizedDuration() {
        String md = logTools.queryLogs("demo-svc", "prod", null, null, null, null, "ERROR", "3h", null, null, 20);

        assertNotNull(md);
        assertTrue(md.contains("[REJECTED]"));
        assertTrue(md.contains("2 小时"));
        verifyNoInteractions(logService);
    }

    @Test
    @DisplayName("合法参数检索到日志并正确返回包含全量字段与未截断堆栈的 JSON 代码块")
    void queryLogs_success() {
        LogDataResp resp = LogDataResp.builder()
                .log(Map.of(
                        "_time", "1700000000000",
                        "_msg", "2026-09-18 10:00:00.123 [ERROR] NullPointerException at OrderController.java:42",
                        "severity", "ERROR",
                        "trace_id", "trace-12345",
                        "service.name", "order-svc"
                ))
                .build();

        when(logService.queryLogsStructured(any())).thenReturn(Collections.singletonList(resp));

        String md = logTools.queryLogs("order-svc", "prod", "NullPointer", null, null, null, "ERROR", "15m", null, null, 20);

        assertNotNull(md);
        assertTrue(md.contains("[SUCCESS]"));
        assertTrue(md.contains("order-svc"));
        assertTrue(md.contains("```json"));
        assertTrue(md.contains("NullPointerException at OrderController.java:42"));
        assertTrue(md.contains("trace-12345"));
        assertTrue(md.contains("下钻提示"));
        verify(logService, times(1)).queryLogsStructured(any());
    }

    @Test
    @DisplayName("通过 traceId 跨服务穿透查询日志时，允许 serviceName 为空并在 JSON 中保留各条日志的微服务与调用信息")
    void queryLogs_byTraceId_success() {
        LogDataResp resp1 = LogDataResp.builder()
                .log(Map.of(
                        "_time", "1700000000000",
                        "_msg", "Request received at gateway",
                        "severity", "INFO",
                        "trace_id", "trace-99999",
                        "service.name", "api-gateway"
                ))
                .build();
        LogDataResp resp2 = LogDataResp.builder()
                .log(Map.of(
                        "_time", "1700000000100",
                        "_msg", "Order created failed: timeout",
                        "severity", "ERROR",
                        "trace_id", "trace-99999",
                        "service.name", "order-svc"
                ))
                .build();

        when(logService.queryLogsStructured(any())).thenReturn(List.of(resp1, resp2));

        String md = logTools.queryLogs(null, "prod", null, "trace-99999", null, null, null, "15m", null, null, 20);

        assertNotNull(md);
        assertTrue(md.contains("[SUCCESS]"));
        assertTrue(md.contains("全链路日志"));
        assertTrue(md.contains("```json"));
        assertTrue(md.contains("api-gateway"));
        assertTrue(md.contains("order-svc"));
        assertTrue(md.contains("trace-99999"));
        verify(logService, times(1)).queryLogsStructured(any());
    }
}
