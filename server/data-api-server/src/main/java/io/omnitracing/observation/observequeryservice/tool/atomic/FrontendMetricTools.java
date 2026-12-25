package io.omnitracing.observation.observequeryservice.tool.atomic;

import io.omnitracing.observation.observequeryservice.model.metric.MetricSeries;
import io.omnitracing.observation.observequeryservice.service.FrontendTraceService;
import io.omnitracing.observation.observequeryservice.tool.support.FrontendMcpSupport;
import io.omnitracing.observation.observequeryservice.tool.support.FrontendMetricQueryService;
import io.omnitracing.observation.observequeryservice.tool.support.FrontendMetricQueryService.FetchedMetric;
import io.omnitracing.observation.observequeryservice.tool.support.FrontendMetricRegistry;
import io.omnitracing.observation.observequeryservice.tool.support.McpMarkdownFormatter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * 前端指标聚合 MCP 工具。
 *
 * <p>聚合使用的指标清单来自 Apollo（{@link FrontendMetricRegistry}），代码中不再硬编码
 * 具体指标名。用户需要自由查询任意前端指标时，请使用通用工具 query_metric_series。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class FrontendMetricTools {

    private static final long ONE_DAY_SECONDS = 24 * 3600L;

    private final FrontendMetricQueryService metricQueryService;
    private final FrontendTraceService frontendTraceService;
    private final FrontendMetricRegistry metricRegistry;
    private final ObjectMapper objectMapper;

    @McpTool(name = "query_frontend_overview",
            description = "查询前端应用总览指标（PV/UV/首屏/API/静态资源等），指标清单来自 Apollo 配置；窗口时间为秒")
    public String queryFrontendOverview(
            @McpToolParam(description = "前端服务名，必填", required = true) String service,
            @McpToolParam(description = "命名空间，默认 prod", required = false) String namespace,
            @McpToolParam(description = "起始秒级时间戳，必填", required = true) Long start,
            @McpToolParam(description = "结束秒级时间戳，必填", required = true) Long end,
            @McpToolParam(description = "采集步长（秒），可选", required = false) Integer step) {
        try {
            String resolvedNamespace = resolveScope(service, namespace);
            FrontendMcpSupport.ensureRange(start, end);

            Map<String, CompletableFuture<FetchedMetric>> futures = new LinkedHashMap<>();
            for (Map.Entry<String, FrontendMetricRegistry.MetricDef> entry : metricRegistry.overviewMetrics().entrySet()) {
                FrontendMetricRegistry.MetricDef definition = entry.getValue();
                futures.put(entry.getKey(), CompletableFuture.supplyAsync(
                        () -> metricQueryService.fetch(definition, service, resolvedNamespace, start, end, step, null)));
            }
            CompletableFuture<Long> uvFuture = CompletableFuture.supplyAsync(
                    () -> frontendTraceService.getUvStats(resolvedNamespace, service, start, end));

            Map<String, FetchedMetric> fetched = new LinkedHashMap<>();
            futures.forEach((role, future) -> fetched.put(role, future.join()));
            long uv = uvFuture.join();

            double pv = totalIncrease(fetched, FrontendMetricRegistry.ROLE_PV);
            double jsError = totalIncrease(fetched, FrontendMetricRegistry.ROLE_JS_ERROR);
            double apiCount = totalIncrease(fetched, FrontendMetricRegistry.ROLE_API_COUNT);
            double apiFailCount = totalIncrease(fetched, FrontendMetricRegistry.ROLE_API_FAIL_COUNT);
            double staticCount = totalIncrease(fetched, FrontendMetricRegistry.ROLE_STATIC_COUNT);
            double staticSuccessCount = totalIncrease(fetched, FrontendMetricRegistry.ROLE_STATIC_SUCCESS_COUNT);

            Map<String, Object> metrics = new LinkedHashMap<>();
            metrics.put("pv", pv);
            metrics.put("uv", uv);
            metrics.put("uvSource", "frontend-uv-stats");
            metrics.put("firstScreenP95", latestMax(fetched, FrontendMetricRegistry.ROLE_FIRST_SCREEN_P95));
            metrics.put("jsError", jsError);
            metrics.put("jsErrorRate", FrontendMcpSupport.safeRatio(jsError, pv));
            metrics.put("apiCount", apiCount);
            metrics.put("apiFailCount", apiFailCount);
            metrics.put("apiSuccessRate", FrontendMcpSupport.safeRatio(apiCount - apiFailCount, apiCount));
            metrics.put("apiDurationP95", latestMax(fetched, FrontendMetricRegistry.ROLE_API_DURATION_P95));
            metrics.put("staticCount", staticCount);
            metrics.put("staticSuccessCount", staticSuccessCount);
            metrics.put("staticFailCount", Math.max(staticCount - staticSuccessCount, 0D));
            metrics.put("staticSuccessRate", FrontendMcpSupport.safeRatio(staticSuccessCount, staticCount));
            metrics.put("staticDurationP95", latestMax(fetched, FrontendMetricRegistry.ROLE_STATIC_DURATION_P95));

            Map<String, Object> metricRefs = new LinkedHashMap<>();
            fetched.forEach((role, item) -> metricRefs.put(role, metricQueryService.describe(item)));

            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("scope", scope(service, resolvedNamespace));
            payload.put("window", window(start, end, step));
            payload.put("metrics", metrics);
            payload.put("metricRefs", metricRefs);
            return toJson(payload);
        } catch (IllegalArgumentException e) {
            return McpMarkdownFormatter.renderRejected(e.getMessage(), "请修正查询参数后重试");
        } catch (Exception e) {
            log.error("query_frontend_overview 执行失败", e);
            return McpMarkdownFormatter.renderError(e.getMessage(), "请确认前端指标和 UV 统计服务可用");
        }
    }

    @McpTool(name = "query_frontend_error_breakdown",
            description = "查询前端错误分类指标（JS/Promise/Ajax/retcode/资源加载/白屏等），分类清单来自 Apollo 配置，支持同比前一天")
    public String queryFrontendErrorBreakdown(
            @McpToolParam(description = "前端服务名，必填", required = true) String service,
            @McpToolParam(description = "命名空间，默认 prod", required = false) String namespace,
            @McpToolParam(description = "起始秒级时间戳，必填", required = true) Long start,
            @McpToolParam(description = "结束秒级时间戳，必填", required = true) Long end,
            @McpToolParam(description = "采集步长（秒），可选", required = false) Integer step,
            @McpToolParam(description = "是否同比前一天，默认 false", required = false) Boolean comparePreviousDay) {
        try {
            String resolvedNamespace = resolveScope(service, namespace);
            FrontendMcpSupport.ensureRange(start, end);
            boolean compare = Boolean.TRUE.equals(comparePreviousDay);

            Map<String, CompletableFuture<Map<String, Object>>> futures = new LinkedHashMap<>();
            for (Map.Entry<String, FrontendMetricRegistry.MetricDef> entry : metricRegistry.errorMetrics().entrySet()) {
                String role = entry.getKey();
                FrontendMetricRegistry.MetricDef definition = entry.getValue();
                futures.put(role, CompletableFuture.supplyAsync(() -> {
                    FetchedMetric current = metricQueryService.fetch(
                            definition, service, resolvedNamespace, start, end, step, null);
                    double value = FrontendMcpSupport.totalIncrease(series(current));
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("key", role);
                    row.put("name", definition.alias());
                    row.putAll(metricQueryService.describe(current));
                    row.put("value", value);
                    if (compare) {
                        FetchedMetric previous = metricQueryService.fetch(
                                definition, service, resolvedNamespace,
                                start - ONE_DAY_SECONDS, end - ONE_DAY_SECONDS, step, null);
                        double previousValue = FrontendMcpSupport.totalIncrease(series(previous));
                        row.put("previousDay", previousValue);
                        row.put("trendPercent", previousValue == 0D
                                ? null
                                : ((value - previousValue) / Math.abs(previousValue)) * 100D);
                    }
                    return row;
                }));
            }

            List<Map<String, Object>> errors = new ArrayList<>();
            for (CompletableFuture<Map<String, Object>> future : futures.values()) {
                errors.add(future.join());
            }

            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("scope", scope(service, resolvedNamespace));
            payload.put("window", window(start, end, step));
            payload.put("comparePreviousDay", compare);
            payload.put("errors", errors);
            return toJson(payload);
        } catch (IllegalArgumentException e) {
            return McpMarkdownFormatter.renderRejected(e.getMessage(), "请修正查询参数后重试");
        } catch (Exception e) {
            log.error("query_frontend_error_breakdown 执行失败", e);
            return McpMarkdownFormatter.renderError(e.getMessage(), "请确认前端指标服务可用");
        }
    }

    @McpTool(name = "query_api_group_stats",
            description = "按标签（status/url）分组统计前端 API 指标，返回每组总请求数、失败数与成功率；指标清单来自 Apollo 配置")
    public String queryApiGroupStats(
            @McpToolParam(description = "前端服务名，必填", required = true) String service,
            @McpToolParam(description = "命名空间，默认 prod", required = false) String namespace,
            @McpToolParam(description = "起始秒级时间戳，必填", required = true) Long start,
            @McpToolParam(description = "结束秒级时间戳，必填", required = true) Long end,
            @McpToolParam(description = "采集步长（秒），可选", required = false) Integer step,
            @McpToolParam(description = "分组标签，默认 status", required = false) String groupKey) {
        try {
            String resolvedNamespace = resolveScope(service, namespace);
            String resolvedGroupKey = groupKey == null || groupKey.isBlank() ? "status" : groupKey;
            FrontendMcpSupport.requireSafeIdentifier("groupKey", resolvedGroupKey);
            FrontendMcpSupport.ensureRange(start, end);

            Map<String, FrontendMetricRegistry.MetricDef> definitions = metricRegistry.apiGroupMetrics();
            List<String> groupBy = List.of(resolvedGroupKey);
            Map<String, Map<String, Object>> rows = new LinkedHashMap<>();
            Map<String, Object> metricRefs = new LinkedHashMap<>();
            for (Map.Entry<String, FrontendMetricRegistry.MetricDef> entry : definitions.entrySet()) {
                FetchedMetric fetched = metricQueryService.fetch(
                        entry.getValue(), service, resolvedNamespace, start, end, step, groupBy);
                metricRefs.put(entry.getKey(), metricQueryService.describe(fetched));
                for (Map<String, Object> item : FrontendMcpSupport.groupIncreaseTotals(series(fetched), resolvedGroupKey)) {
                    String group = String.valueOf(item.get("group"));
                    Map<String, Object> row = rows.computeIfAbsent(group, FrontendMetricTools::initialGroupRow);
                    row.put(entry.getKey(), item.get("total"));
                }
            }

            List<Map<String, Object>> groups = new ArrayList<>(rows.values());
            for (Map<String, Object> row : groups) {
                Object total = row.get(FrontendMetricRegistry.ROLE_TOTAL);
                Object statusErr = row.get(FrontendMetricRegistry.ROLE_STATUS_ERR);
                row.put("successRate", total == null || statusErr == null
                        ? null
                        : FrontendMcpSupport.safeRatio((Double) total - (Double) statusErr, (Double) total));
            }
            groups.sort((a, b) -> Double.compare(
                    nullSafe((Double) b.get(FrontendMetricRegistry.ROLE_TOTAL)),
                    nullSafe((Double) a.get(FrontendMetricRegistry.ROLE_TOTAL))));

            FrontendMetricRegistry.MetricDef totalDefinition = definitions.get(FrontendMetricRegistry.ROLE_TOTAL);

            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("scope", scope(service, resolvedNamespace));
            payload.put("window", window(start, end, step));
            payload.put("groupKey", resolvedGroupKey);
            payload.put("baseMetric", totalDefinition == null ? null : totalDefinition.metricKey());
            payload.put("metricRefs", metricRefs);
            payload.put("groups", groups);
            return toJson(payload);
        } catch (IllegalArgumentException e) {
            return McpMarkdownFormatter.renderRejected(e.getMessage(), "请修正查询参数后重试");
        } catch (Exception e) {
            log.error("query_api_group_stats 执行失败", e);
            return McpMarkdownFormatter.renderError(e.getMessage(), "请确认前端 API 指标可用");
        }
    }

    private static List<MetricSeries> series(FetchedMetric fetched) {
        return fetched.data().getMetricSeries() == null ? List.of() : fetched.data().getMetricSeries();
    }

    /** 角色未在配置中声明时返回 0，不影响其他指标展示 */
    private static double totalIncrease(Map<String, FetchedMetric> fetched, String role) {
        FetchedMetric item = fetched.get(role);
        return item == null ? 0D : FrontendMcpSupport.totalIncrease(series(item));
    }

    /** 角色未在配置中声明时返回 null */
    private static Double latestMax(Map<String, FetchedMetric> fetched, String role) {
        FetchedMetric item = fetched.get(role);
        return item == null ? null : FrontendMcpSupport.latestMax(series(item));
    }

    private static Map<String, Object> initialGroupRow(String group) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("group", group);
        row.put(FrontendMetricRegistry.ROLE_TOTAL, null);
        row.put(FrontendMetricRegistry.ROLE_STATUS_ERR, null);
        row.put(FrontendMetricRegistry.ROLE_RETCODE_ERR, null);
        row.put("successRate", null);
        return row;
    }

    private static double nullSafe(Double value) {
        return value == null ? 0D : value;
    }

    private String resolveScope(String service, String namespace) {
        FrontendMcpSupport.requireSafeIdentifier("service", service);
        String resolvedNamespace = namespace == null || namespace.isBlank() ? "prod" : namespace;
        FrontendMcpSupport.requireSafeIdentifier("namespace", resolvedNamespace);
        return resolvedNamespace;
    }

    private Map<String, Object> scope(String service, String namespace) {
        Map<String, Object> scope = new LinkedHashMap<>();
        scope.put("service", service);
        scope.put("namespace", namespace);
        return scope;
    }

    private Map<String, Object> window(Long start, Long end, Integer step) {
        Map<String, Object> window = new LinkedHashMap<>();
        window.put("start", start);
        window.put("end", end);
        if (step != null) {
            window.put("step", step);
        }
        return window;
    }

    private String toJson(Object payload) throws Exception {
        return objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(payload);
    }
}
