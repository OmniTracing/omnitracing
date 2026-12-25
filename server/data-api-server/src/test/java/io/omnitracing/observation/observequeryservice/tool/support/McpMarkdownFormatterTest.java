package io.omnitracing.observation.observequeryservice.tool.support;

import io.omnitracing.observation.core.model.log.LogDataResp;
import io.omnitracing.observation.core.model.trace.TraceBriefInfo;
import io.omnitracing.observation.core.model.trace.TraceQueryResult;
import io.omnitracing.observation.observequeryservice.model.event.EventListResult;
import io.omnitracing.observation.observequeryservice.tool.dto.aggregate.IncidentDiagnosisReport;
import io.omnitracing.observation.observequeryservice.tool.dto.aggregate.ServiceOverviewResult;
import io.omnitracing.observation.observequeryservice.tool.dto.log.LogQueryResult;
import io.omnitracing.observation.observequeryservice.model.metric.Metric;
import io.omnitracing.observation.observequeryservice.model.metric.MetricGroup;
import io.omnitracing.observation.observequeryservice.model.metric.MetricGroupCategory;
import io.omnitracing.observation.observequeryservice.model.metric.MetricLabel;
import io.omnitracing.observation.observequeryservice.tool.dto.metric.CategorizedMetricsResult;
import io.omnitracing.observation.observequeryservice.tool.dto.metric.MetricSeriesSummary;
import io.omnitracing.observation.observequeryservice.tool.dto.topology.TopologyResult;
import io.omnitracing.observation.observequeryservice.tool.dto.trace.ErrorSpanInfo;
import io.omnitracing.observation.observequeryservice.tool.dto.trace.LoopingCallPattern;
import io.omnitracing.observation.observequeryservice.tool.dto.trace.SlowSpanInfo;
import io.omnitracing.observation.observequeryservice.tool.dto.trace.TraceSummary;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class McpMarkdownFormatterTest {

    @Test
    @DisplayName("验证安全拦截卡片格式化（含拦截原因与自愈修正指引）")
    void testRenderRejected() {
        String md = McpMarkdownFormatter.renderRejected("服务名必填", "请补充 serviceName 参数");
        assertTrue(md.contains("### 🚫 [REJECTED] 查询请求被安全护栏拦截"));
        assertTrue(md.contains("> **拦截原因**: 服务名必填"));
        assertTrue(md.contains("> 💡 **修正建议**: 请补充 serviceName 参数"));
    }

    @Test
    @DisplayName("验证空数据卡片格式化（含结果说明与调整建议）")
    void testRenderEmpty() {
        String md = McpMarkdownFormatter.renderEmpty("指定时间段无日志", "可尝试扩大时间范围至 1h");
        assertTrue(md.contains("### ℹ️ [EMPTY] 未检索到数据"));
        assertTrue(md.contains("> **结果说明**: 指定时间段无日志"));
        assertTrue(md.contains("> 💡 **调整建议**: 可尝试扩大时间范围至 1h"));
    }

    @Test
    @DisplayName("验证异常执行卡片格式化（含异常详情与排查指引）")
    void testRenderError() {
        String md = McpMarkdownFormatter.renderError("连接超时", "请检查网络配置");
        assertTrue(md.contains("### ❌ [ERROR] 服务执行异常"));
        assertTrue(md.contains("> **异常详情**: 连接超时"));
        assertTrue(md.contains("> 💡 **排查指引**: 请检查网络配置"));
    }

    @Test
    @DisplayName("验证通用 GFM 表格构建器及异常字符清洗")
    void testRenderTable() {
        List<String> headers = List.of("姓名", "说明|备注");
        List<List<String>> rows = List.of(
                List.of("Alice", "Multi\nLine\r\nText"),
                List.of("Bob", "带有|竖线的内容")
        );

        String table = McpMarkdownFormatter.renderTable(headers, rows);
        assertTrue(table.contains("| 姓名 | 说明\\|备注 |"));
        assertTrue(table.contains("| :--- | :--- |"));
        assertTrue(table.contains("Multi Line Text"));
        assertFalse(table.contains("\nText"));
    }

    @Test
    @DisplayName("验证链路追踪诊断摘要格式化（含 N+1 预警表、慢 Span 与错误 Span）")
    void testRenderTraceSummary() {
        TraceSummary summary = TraceSummary.builder()
                .traceId("trace-test-001")
                .totalDurationMs(1250.5)
                .spanCount(42)
                .serviceCount(3)
                .services(List.of("order-svc", "pay-svc"))
                .loopingPatterns(List.of(
                        LoopingCallPattern.builder()
                                .serviceName("order-svc")
                                .operationName("SELECT /order")
                                .count(25)
                                .totalDurationMs(800.0)
                                .percentageOfTotal(64.0)
                                .warning("[N+1 Warning] 密集循环查库")
                                .build()
                ))
                .slowSpans(List.of(
                        SlowSpanInfo.builder()
                                .spanId("span-slow-1")
                                .serviceName("order-svc")
                                .operationName("DB query")
                                .selfTimeMs(400.0)
                                .durationMs(500.0)
                                .build()
                ))
                .errorSpans(List.of(
                        ErrorSpanInfo.builder()
                                .spanId("span-err-1")
                                .serviceName("pay-svc")
                                .operationName("POST /pay")
                                .errorType("TimeoutException")
                                .errorMessage("Gateway Timeout")
                                .build()
                ))
                .summaryText("发现严重微循环插库")
                .build();

        String md = McpMarkdownFormatter.renderTraceSummary(summary);
        assertTrue(md.contains("### ✅ [SUCCESS] 链路分析报告 (`trace-test-001`)"));
        assertTrue(md.contains("⚠️ 微循环 / N+1 瓶颈预警"));
        assertTrue(md.contains("密集循环查库"));
        assertTrue(md.contains("⏱️ Top 慢调用 (Self-Time)"));
        assertTrue(md.contains("❌ 异常与错误 Span"));
        assertTrue(md.contains("TimeoutException"));
    }

    @Test
    @DisplayName("验证日志检索结果格式化（含状态头与 JSON 代码块）")
    void testRenderLogQueryResult() {
        Map<String, Object> log1 = new LinkedHashMap<>();
        log1.put("_time", "2026-09-21 14:20:00");
        log1.put("severity", "ERROR");
        log1.put("service.name", "order-svc");
        log1.put("trace_id", "tid-12345");
        log1.put("code", 500);
        log1.put("_msg", "NullPointerException: user cannot be null\n    at com.example.OrderService.process(OrderService.java:42)");

        Map<String, Object> log2 = new LinkedHashMap<>();
        log2.put("_time", "2026-09-21 14:20:01");
        log2.put("severity", "WARN");
        log2.put("service.name", "order-svc");
        log2.put("code", 400);
        log2.put("_msg", "Slow query execution taking 1500ms");

        LogQueryResult result = LogQueryResult.builder()
                .serviceName("order-svc")
                .namespace("prod")
                .totalReturned(2)
                .querySummary("命中 2 条 ERROR 日志")
                .logs(List.of(
                        LogDataResp.builder().log(log1).build(),
                        LogDataResp.builder().log(log2).build()
                ))
                .build();

        String md = McpMarkdownFormatter.renderLogQueryResult(result);
        assertTrue(md.contains("### ✅ [SUCCESS] 服务 'order-svc' (namespace='prod') 日志检索完成"));
        assertTrue(md.contains("```json"));
        assertTrue(md.contains("NullPointerException: user cannot be null"));
        assertTrue(md.contains("OrderService.java:42"));
        assertTrue(md.contains("tid-12345"));
        assertTrue(md.contains("下钻提示"));
    }

    @Test
    @DisplayName("验证指标时序分析摘要格式化（含趋势评定与降采样表格）")
    void testRenderMetricSeriesSummary() {
        MetricSeriesSummary summary = MetricSeriesSummary.builder()
                .metricName("container_cpu_usage")
                .metricAlias("cpu")
                .unit("%")
                .serviceName("order-svc")
                .namespace("prod")
                .min(10.0)
                .max(92.5)
                .avg(45.0)
                .current(88.0)
                .trend("SPIKE")
                .sampledPoints(List.of(
                        new MetricSeriesSummary.SampledPoint("14:00:00", 10.0),
                        new MetricSeriesSummary.SampledPoint("14:15:00", 92.5)
                ))
                .build();

        String md = McpMarkdownFormatter.renderMetricSeriesSummary(summary);
        assertTrue(md.contains("### ✅ [SUCCESS] 指标时序分析: `cpu` (order-svc)"));
        assertTrue(md.contains("🔴 `SPIKE` (突刺/剧增)"));
        assertTrue(md.contains("峰值=`92.50%`"));
        assertTrue(md.contains("降采样时序关键点"));
    }

    @Test
    @DisplayName("验证服务依赖拓扑格式化（含上下游分组展示）")
    void testRenderTopologyResult() {
        TopologyResult topology = TopologyResult.builder()
                .serviceName("order-svc")
                .namespace("prod")
                .upstreamNodes(List.of("api-gateway"))
                .downstreamNodes(List.of("user-svc", "db-mysql"))
                .build();

        String md = McpMarkdownFormatter.renderTopologyResult(topology);
        assertTrue(md.contains("### 🔗 服务依赖拓扑关系: `order-svc` (环境: `prod`)"));
        assertTrue(md.contains("⬆️ 上游调用方 (共 1 个)"));
        assertTrue(md.contains("`api-gateway`"));
        assertTrue(md.contains("⬇️ 下游被依赖方 (共 2 个)"));
        assertTrue(md.contains("`user-svc`"));
    }

    @Test
    @DisplayName("验证运维变更事件列表格式化（含表格与归因建议）")
    void testRenderEventListResult() {
        EventListResult eventList = EventListResult.builder()
                .total(1)
                .list(List.of(
                        Map.of(
                                "timestamp", 1726640000L,
                                "source", "deploy",
                                "type", "Release",
                                "title", "Release v2.4.1",
                                "status", "SUCCESS",
                                "operator", "john"
                        )
                ))
                .build();

        String md = McpMarkdownFormatter.renderEventListResult("order-svc", "prod", eventList);
        assertTrue(md.contains("### 🚀 运维变更事件列表: `order-svc` (环境: `prod`)"));
        assertTrue(md.contains("Release v2.4.1"));
        assertTrue(md.contains("SUCCESS (john)"));
        assertTrue(md.contains("80% 的线上故障通常由变更引入"));
    }

    @Test
    @DisplayName("验证服务全景体检报告综合渲染")
    void testRenderServiceOverview() {
        ServiceOverviewResult overview = ServiceOverviewResult.builder()
                .serviceName("order-svc")
                .namespace("prod")
                .duration("1h")
                .healthStatus("CRITICAL")
                .healthSummary("- **健康度判定**: `CRITICAL`\n")
                .goldenMetrics(Map.of("error_rate", MetricSeriesSummary.builder()
                        .metricAlias("error_rate")
                        .unit("%")
                        .max(12.5)
                        .current(10.0)
                        .avg(2.0)
                        .trend("SPIKE")
                        .build()))
                .recentErrorLogs(List.of(
                        LogDataResp.builder().log(Map.of("_time", "14:20:00", "severity", "ERROR", "_msg", "NullPointer")).build()
                ))
                .recentChangeEvents(Collections.emptyList())
                .topology(TopologyResult.builder()
                        .serviceName("order-svc")
                        .namespace("prod")
                        .upstreamNodes(List.of("gw"))
                        .downstreamNodes(List.of("db"))
                        .build())
                .build();

        String md = McpMarkdownFormatter.renderServiceOverview(overview);
        assertTrue(md.contains("# 🏥 服务全景综合体检报告: `order-svc` (环境: `prod`)"));
        assertTrue(md.contains("🔴 `CRITICAL` (严重受损 / 需立即处置)"));
        assertTrue(md.contains("黄金指标表现矩阵"));
        assertTrue(md.contains("🔴 严重 (> 5%)"));
    }

    @Test
    @DisplayName("验证故障定界诊断简报综合渲染")
    void testRenderIncidentDiagnosisReport() {
        IncidentDiagnosisReport report = IncidentDiagnosisReport.builder()
                .incidentId("INC-1001")
                .serviceName("order-svc")
                .namespace("prod")
                .alertName("High Latency")
                .alertTimestamp(1726640000L)
                .suspectedRootCauses(List.of("【高嫌疑度变更】上线了新版本"))
                .correlatedChanges(List.of("Release v2.0"))
                .correlatedErrorLogs(List.of(
                        LogDataResp.builder().log(Map.of("_time", "14:00:00", "severity", "ERROR", "_msg", "SocketTimeout")).build()
                ))
                .topology(TopologyResult.builder().downstreamNodes(List.of("db")).build())
                .build();

        String md = McpMarkdownFormatter.renderIncidentDiagnosisReport(report);
        assertTrue(md.contains("# 🔍 故障根因快速定界简报 [单号: `INC-1001`]"));
        assertTrue(md.contains("🎯 根因嫌疑推断线索"));
        assertTrue(md.contains("【高嫌疑度变更】上线了新版本"));
        assertTrue(md.contains("建议智能体后续行动步骤"));
    }

    @Test
    @DisplayName("验证 TraceQueryResult 结构链路列表 Markdown 渲染（包含耗时、状态、时间与接口）")
    void testRenderTraceList_withTraceQueryResult() {
        LinkedHashMap<String, TraceBriefInfo> traces = new LinkedHashMap<>();
        traces.put("trace-001", TraceBriefInfo.builder()
                .traceId("trace-001")
                .api("POST /api/demo/auth")
                .duration(125000L) // 125ms
                .startTime(1711234567890L)
                .success(false)
                .build());
        traces.put("trace-002", TraceBriefInfo.builder()
                .traceId("trace-002")
                .api("GET /api/demo/profile")
                .duration(8500L) // 8.5ms
                .startTime(1711234568000L)
                .success(true)
                .build());

        TraceQueryResult queryResult = new TraceQueryResult(traces, "cursor-next-page");

        String md = McpMarkdownFormatter.renderTraceList("auth-service", "prod", queryResult, 10);

        assertNotNull(md);
        assertTrue(md.contains("### ✅ [SUCCESS] 成功检索到服务 'auth-service' (namespace='prod') 的链路列表"));
        assertTrue(md.contains("- **匹配链路数**: `2 条`"));
        assertTrue(md.contains("- **分页游标**: `cursor-next-page`"));
        assertTrue(md.contains("| 序号 | Trace ID |"));
        assertTrue(md.contains("`trace-001`"));
        assertTrue(md.contains("🔴 异常"));
        assertTrue(md.contains("125.00ms"));
        assertTrue(md.contains("`POST /api/demo/auth`"));
        assertTrue(md.contains("`trace-002`"));
        assertTrue(md.contains("🟢 正常"));
        assertTrue(md.contains("8.50ms"));
        assertTrue(md.contains("`GET /api/demo/profile`"));
        assertTrue(md.contains("get_trace_detail_summary"));
    }

    @Test
    @DisplayName("验证空链路列表时返回标准的 EMPTY 卡片，而不是伪装的 SUCCESS 卡片")
    void testRenderTraceList_empty() {
        TraceQueryResult emptyResult = new TraceQueryResult(new LinkedHashMap<>(), null);

        String md = McpMarkdownFormatter.renderTraceList("auth-service", "prod", emptyResult, 10);

        assertNotNull(md);
        assertTrue(md.contains("### ℹ️ [EMPTY] 未检索到数据"));
        assertTrue(md.contains("auth-service"));
        assertTrue(md.contains("未查询到匹配的链路数据"));
        assertTrue(md.contains("调整建议"));
    }

    @Test
    @DisplayName("验证兼容底层原始 Map 结构（包含 traces 子 Map）")
    void testRenderTraceList_withMapFormat() {
        Map<String, Object> traceMap = new LinkedHashMap<>();
        traceMap.put("t-map-1", Map.of(
                "traceId", "t-map-1",
                "api", "/api/order",
                "duration", 50000L,
                "startTime", 1700000000000L,
                "success", true
        ));
        Map<String, Object> rawData = Map.of(
                "traces", traceMap,
                "next_cursor", "cur-1"
        );

        String md = McpMarkdownFormatter.renderTraceList("order-svc", "prod", rawData, 10);

        assertNotNull(md);
        assertTrue(md.contains("[SUCCESS]"));
        assertTrue(md.contains("`t-map-1`"));
        assertTrue(md.contains("🟢 正常"));
        assertTrue(md.contains("50.00ms"));
        assertTrue(md.contains("/api/order"));
    }

    @Test
    @DisplayName("验证分类指标元数据渲染（仅系统指标，含分类标题、维度、说明与下钻提示）")
    void testRenderCategorizedMetrics_systemOnly() {
        Metric m = new Metric();
        m.setId(101L);
        m.setMetricKey("container_cpu_usage_percent");
        m.setMetricAlias("CPU利用率");
        m.setUnit("%");

        MetricLabel label = new MetricLabel();
        label.setLabelKey("pod");

        MetricGroup group = new MetricGroup();
        group.setMetricGroupId(10L);
        group.setMetricGroupKey("apm_app");
        group.setMetricGroupAlias("应用性能指标组");
        group.setMetricGroupKeyDesc("用于监控容器和微服务的应用层基础表现");
        group.setLabels(List.of(label));
        group.setMetrics(List.of(m));

        Map<MetricGroupCategory, List<MetricGroup>> categorized = new LinkedHashMap<>();
        categorized.put(MetricGroupCategory.APM, List.of(group));

        CategorizedMetricsResult result = CategorizedMetricsResult.builder()
                .serviceName(null)
                .categorizedGroups(categorized)
                .totalSystemMetrics(1)
                .totalCustomMetrics(0)
                .build();

        String md = McpMarkdownFormatter.renderCategorizedMetrics(result);

        assertNotNull(md);
        assertTrue(md.contains("### 📊 系统可用指标语义库 (共 1 项系统指标已建模)"));
        assertTrue(md.contains("#### 🚀 应用性能指标 (APM, 共 1 项)"));
        assertTrue(md.contains("| 指标组 Key | 指标组名称 | 指标 Key | 语义别名 | 单位 | 可用过滤维度 (Labels) | 描述 |"));
        assertTrue(md.contains("`apm_app`"));
        assertTrue(md.contains("应用性能指标组"));
        assertTrue(md.contains("`container_cpu_usage_percent`"));
        assertTrue(md.contains("`CPU利用率`"));
        assertTrue(md.contains("%"));
        assertTrue(md.contains("`pod`"));
        assertTrue(md.contains("用于监控容器和微服务的应用层基础表现"));
        assertTrue(md.contains("传入 `service_name` 参数可组合查询该微服务特有的业务自定义指标组"));
    }

    @Test
    @DisplayName("验证分类指标元数据渲染（系统指标 + 应用自定义指标组合渲染）")
    void testRenderCategorizedMetrics_withCustom() {
        Metric m1 = new Metric();
        m1.setId(101L);
        m1.setMetricKey("http_server_requests_seconds_count");
        m1.setMetricAlias("QPS");
        m1.setUnit("req/s");

        MetricGroup g1 = new MetricGroup();
        g1.setMetricGroupId(10L);
        g1.setMetricGroupKey("apm_http");
        g1.setMetricGroupAlias("HTTP服务");
        g1.setMetrics(List.of(m1));

        Metric m2 = new Metric();
        m2.setId(201L);
        m2.setMetricKey("biz_order_count");
        m2.setMetricAlias("支付单量");
        m2.setUnit("单");

        MetricGroup g2 = new MetricGroup();
        g2.setMetricGroupId(20L);
        g2.setMetricGroupKey("biz_order");
        g2.setMetricGroupAlias("交易业务");
        g2.setMetrics(List.of(m2));

        Map<MetricGroupCategory, List<MetricGroup>> categorized = new LinkedHashMap<>();
        categorized.put(MetricGroupCategory.APM, List.of(g1));
        categorized.put(MetricGroupCategory.CUSTOM, List.of(g2));

        CategorizedMetricsResult result = CategorizedMetricsResult.builder()
                .serviceName("order-service")
                .categorizedGroups(categorized)
                .totalSystemMetrics(1)
                .totalCustomMetrics(1)
                .build();

        String md = McpMarkdownFormatter.renderCategorizedMetrics(result);

        assertNotNull(md);
        assertTrue(md.contains("### 📊 系统与服务可用指标语义库 (系统指标 1 项, 服务 'order-service' 自定义指标 1 项)"));
        assertTrue(md.contains("#### 🚀 应用性能指标 (APM, 共 1 项)"));
        assertTrue(md.contains("#### 🎯 应用自定义指标 (CUSTOM, 共 1 项)"));
        assertTrue(md.contains("`biz_order_count`"));
        assertTrue(md.contains("`支付单量`"));
        assertTrue(md.contains("单"));
        assertTrue(md.contains("查询微服务 `order-service` 自定义指标时序时，请在 `query_metric_series` 中传入对应的 `serviceName`"));
    }

    @Test
    @DisplayName("验证指定微服务但无自定义指标时，提示未登记")
    void testRenderCategorizedMetrics_withService_emptyCustom() {
        CategorizedMetricsResult result = CategorizedMetricsResult.builder()
                .serviceName("cart-service")
                .categorizedGroups(Collections.emptyMap())
                .totalSystemMetrics(0)
                .totalCustomMetrics(0)
                .build();

        String md = McpMarkdownFormatter.renderCategorizedMetrics(result);

        assertNotNull(md);
        assertTrue(md.contains("微服务 `cart-service` 暂未登记业务自定义指标"));
    }
}
