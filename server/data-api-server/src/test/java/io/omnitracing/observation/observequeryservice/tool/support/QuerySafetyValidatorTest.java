package io.omnitracing.observation.observequeryservice.tool.support;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class QuerySafetyValidatorTest {

    private final QuerySafetyValidator validator = new QuerySafetyValidator();

    @Test
    @DisplayName("服务名为空或全空格时，拦截并给出引导建议")
    void rejectEmptyServiceName() {
        TimeRange range = new TimeRange(1000L, 2000L);
        ValidationResult result = validator.validateLogQuery("", "prod", range, 20);

        assertFalse(result.isValid());
        assertTrue(result.getReason().contains("serviceName"));
        assertNotNull(result.getSuggestion());
    }

    @Test
    @DisplayName("指定 traceId 时允许 serviceName 为空")
    void allowEmptyServiceNameWithTraceId() {
        TimeRange range = new TimeRange(1000L, 2000L);
        ValidationResult result = validator.validateLogQuery("", "prod", "trace-12345", range, 20);

        assertTrue(result.isValid());
    }

    @Test
    @DisplayName("命名空间为空或全空格时，拦截并给出引导建议")
    void rejectEmptyNamespace() {
        TimeRange range = new TimeRange(1000L, 2000L);
        ValidationResult result = validator.validateLogQuery("demo-svc", "   ", range, 20);

        assertFalse(result.isValid());
        assertTrue(result.getReason().contains("namespace"));
        assertNotNull(result.getSuggestion());
    }

    @Test
    @DisplayName("日志查询时间跨度超过 2 小时时，拦截并建议缩小窗口")
    void rejectOversizedLogQueryTimeWindow() {
        // 3 hours = 10800 seconds > 7200 seconds (2h)
        TimeRange range = new TimeRange(10000L, 20800L);
        ValidationResult result = validator.validateLogQuery("demo-svc", "prod", range, 20);

        assertFalse(result.isValid());
        assertTrue(result.getReason().contains("2 小时") || result.getReason().contains("2h"));
        assertTrue(result.getSuggestion().contains("缩小时间窗口") || result.getSuggestion().contains("duration"));
    }

    @Test
    @DisplayName("链路追踪查询时间跨度超过 2 小时时，拦截")
    void rejectOversizedTraceQueryTimeWindow() {
        TimeRange range = new TimeRange(10000L, 20800L);
        ValidationResult result = validator.validateTraceQuery("demo-svc", "prod", range, 10);

        assertFalse(result.isValid());
        assertTrue(result.getReason().contains("2 小时") || result.getReason().contains("2h"));
    }

    @Test
    @DisplayName("指标查询时间跨度超过 24 小时时，拦截")
    void rejectOversizedMetricQueryTimeWindow() {
        // 25 hours = 90000s > 86400s (24h)
        TimeRange range = new TimeRange(10000L, 100000L);
        ValidationResult result = validator.validateMetricQuery("demo-svc", "prod", range);

        assertFalse(result.isValid());
        assertTrue(result.getReason().contains("24 小时") || result.getReason().contains("24h"));
    }

    @Test
    @DisplayName("合法入参时通过校验，并对超出安全上限的 limit 进行截断约束")
    void clampLimitAndPassValidQuery() {
        TimeRange range = new TimeRange(10000L, 13600L); // 1 hour
        ValidationResult result = validator.validateLogQuery("demo-svc", "prod", range, 500);

        assertTrue(result.isValid());
        // Limit clamped from 500 to max 100
        assertEquals(100, result.getClampedLimit());
    }
}
