package io.omnitracing.observation.observequeryservice.tool.support;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LogQueryBuilderTest {

    private final LogQueryBuilder builder = new LogQueryBuilder();

    @Test
    @DisplayName("根据服务名与命名空间生成合规的基础日志查询语句")
    void buildBasicQuery() {
        String q = builder.buildQuery("order-svc", "prod", null, null);
        assertEquals("service.name: \"order-svc\" AND service.namespace: \"prod\"", q);
    }

    @Test
    @DisplayName("指定日志级别与关键词时，安全拼接过滤条件并转义特殊字符")
    void buildQueryWithLevelAndKeyword() {
        String q = builder.buildQuery("payment-svc", "test", "Connection \"timeout\"", "ERROR");
        assertTrue(q.contains("service.name: \"payment-svc\""));
        assertTrue(q.contains("service.namespace: \"test\""));
        assertTrue(q.contains("severity: \"ERROR\""));
        assertTrue(q.contains("Connection \\\"timeout\\\""));
    }
}
