package io.omnitracing.observation.observequeryservice.tool.atomic;

import io.omnitracing.observation.observequeryservice.model.metric.LabelFilter;
import io.omnitracing.observation.observequeryservice.model.metric.MetricSeries;
import io.omnitracing.observation.observequeryservice.model.metric.MetricSeriesData;
import io.omnitracing.observation.observequeryservice.model.metric.MetricSeriesQueryRequest;
import io.omnitracing.observation.observequeryservice.service.MetricService;
import io.omnitracing.observation.observequeryservice.tool.dto.metric.CategorizedMetricsResult;
import io.omnitracing.observation.observequeryservice.tool.dto.metric.MetricSeriesSummary;
import io.omnitracing.observation.observequeryservice.tool.support.McpMarkdownFormatter;
import io.omnitracing.observation.observequeryservice.tool.support.MetricAliasResolver;
import io.omnitracing.observation.observequeryservice.tool.support.QuerySafetyValidator;
import io.omnitracing.observation.observequeryservice.tool.support.TimeRange;
import io.omnitracing.observation.observequeryservice.tool.support.TimeRangeParser;
import io.omnitracing.observation.observequeryservice.tool.support.ValidationResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * 依托语义元数据层的指标查询工具（L1 Metric Tools）
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class MetricTools {

    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter
            .ofPattern("HH:mm:ss")
            .withZone(ZoneId.of("Asia/Shanghai"));

    private final MetricService metricService;
    private final MetricAliasResolver metricAliasResolver;
    private final TimeRangeParser timeRangeParser;
    private final QuerySafetyValidator querySafetyValidator;

    @McpTool(name = "query_metric_series", description = "查询指定微服务的指标时序数据（通过指标组英文名 metric_group_key 与指标名 metric_name 唯一定位，自动完成 PromQL 编译与时序统计）")
    public String queryMetricSeries(
            @McpToolParam(description = "服务名称，必填，如 order-service", required = true) String serviceName,
            @McpToolParam(description = "命名空间/环境，必填，如 prod/test", required = true) String namespace,
            @McpToolParam(description = "指标组英文名（metric_group_key），用于唯一约束定位指标组，如 apm_app, system_container 或业务自定义指标组 Key（可通过 list_available_metrics 查询获取）", required = true) String metricGroupKey,
            @McpToolParam(description = "指标名称（metric_key）或语义别名，必填，如 container_cpu_usage_percent, cpu, qps, latency 或业务自定义指标 Key", required = true) String metricName,
            @McpToolParam(description = "相对时间跨度，如 15m/1h/6h，最大限制 24 小时，默认 1h", required = false) String duration,
            @McpToolParam(description = "起始秒级时间戳，可选", required = false) Long startTime,
            @McpToolParam(description = "结束秒级时间戳，可选", required = false) Long endTime,
            @McpToolParam(description = "采集步长（秒），默认自动匹配（如 60）", required = false) Integer step) {

        TimeRange timeRange = timeRangeParser.parse(
                (duration == null || duration.trim().isEmpty()) ? "1h" : duration,
                startTime, endTime);

        ValidationResult validation = querySafetyValidator.validateMetricQuery(serviceName, namespace, timeRange);
        if (!validation.isValid()) {
            return McpMarkdownFormatter.renderRejected(validation.getReason(), validation.getSuggestion());
        }

        // 依托语义元数据层解析指标 ID (结合 metricGroupKey 与 metricName 进行唯一约束定位)
        Optional<MetricAliasResolver.ResolvedMetric> resolvedOpt = metricAliasResolver.resolve(metricGroupKey, metricName, serviceName);
        if (resolvedOpt.isEmpty()) {
            if (metricGroupKey != null && !metricGroupKey.trim().isEmpty()) {
                List<String> inGroup = metricAliasResolver.listAvailableAliasesInGroup(metricGroupKey, serviceName);
                String suggestion = inGroup.isEmpty()
                        ? String.format("未找到指标组 '%s'，请调用 list_available_metrics 核对指标组英文名", metricGroupKey)
                        : String.format("指标组 '%s' 支持的指标包括: %s，请从中选择指标名称重试", metricGroupKey, inGroup);
                return McpMarkdownFormatter.renderEmpty(
                        String.format("未能在指标组 '%s' 中识别指标名称 '%s'", metricGroupKey, metricName),
                        suggestion
                );
            }
            List<String> available = metricAliasResolver.listAvailableAliases(serviceName);
            return McpMarkdownFormatter.renderEmpty(
                    String.format("未能在语义元数据层识别指标名称 '%s'", metricName),
                    "当前支持的常用指标语义名包括: " + available + "，建议同时传入 metric_group_key（指标组英文名）以精确定位"
            );
        }

        MetricAliasResolver.ResolvedMetric resolved = resolvedOpt.get();
        int resolvedStep = (step == null || step <= 0) ? Math.max(15, (int) (timeRange.getDurationSeconds() / 60)) : step;

        List<LabelFilter> filters = new ArrayList<>();
        filters.add(new LabelFilter("service_name", "=", Collections.singletonList(serviceName.trim())));

        MetricSeriesQueryRequest request = MetricSeriesQueryRequest.builder()
                .metricGroupId(resolved.getMetricGroupId())
                .metricId(resolved.getMetricId())
                .namespace(namespace.trim())
                .startTime(timeRange.getStartTime())
                .endTime(timeRange.getEndTime())
                .step(resolvedStep)
                .labelFilters(filters)
                .build();

        try {
            MetricSeriesData seriesData = metricService.queryMetricSeries(request);
            if (seriesData == null || seriesData.getMetricSeries() == null || seriesData.getMetricSeries().isEmpty()) {
                return McpMarkdownFormatter.renderEmpty(
                        String.format("未检索到服务 '%s' 关于指标 '%s' 的时序数据", serviceName, resolved.getMetricAlias()),
                        "请确认该时间窗口内服务是否有流量，或检查命名空间与服务名称是否精确对应"
                );
            }

            MetricSeriesSummary summary = buildSeriesSummary(seriesData, resolved, serviceName, namespace);
            return McpMarkdownFormatter.renderMetricSeriesSummary(summary);
        } catch (Exception e) {
            log.error("查询指标时序异常: serviceName={}, metricGroupKey={}, metricName={}", serviceName, metricGroupKey, metricName, e);
            return McpMarkdownFormatter.renderError("指标数据服务查询失败: " + e.getMessage(), "请确认 observe-data-serve 服务连通性");
        }
    }

    @McpTool(name = "list_available_metrics", description = "获取系统与指定微服务当前已在语义元数据层建模的可用指标列表与维度定义（包括 APM、机器、PaaS、前端等系统指标及业务自定义指标）")
    public String listAvailableMetrics(
            @McpToolParam(description = "微服务名称，可选；当提供时额外检索该服务特有的业务自定义指标组", required = false) String serviceName) {
        CategorizedMetricsResult result = metricAliasResolver.getCategorizedMetrics(serviceName);
        return McpMarkdownFormatter.renderCategorizedMetrics(result);
    }

    public String listAvailableMetrics() {
        return listAvailableMetrics(null);
    }

    private MetricSeriesSummary buildSeriesSummary(MetricSeriesData seriesData, MetricAliasResolver.ResolvedMetric resolved,
                                                   String serviceName, String namespace) {
        List<Double> allValues = new ArrayList<>();
        List<MetricSeriesSummary.SampledPoint> sampled = new ArrayList<>();

        for (MetricSeries s : seriesData.getMetricSeries()) {
            if (s.getValues() != null && s.getTimeStamp() != null) {
                int size = Math.min(s.getValues().size(), s.getTimeStamp().size());
                for (int i = 0; i < size; i++) {
                    Double val = s.getValues().get(i);
                    if (val != null) {
                        allValues.add(val);
                    }
                }
                // 降采样提取最多 12 个点
                int stepInterval = Math.max(1, size / 12);
                for (int i = 0; i < size; i += stepInterval) {
                    Double v = s.getValues().get(i);
                    Long t = s.getTimeStamp().get(i);
                    if (v != null && t != null) {
                        sampled.add(new MetricSeriesSummary.SampledPoint(
                                TIME_FORMATTER.format(Instant.ofEpochSecond(t)),
                                Math.round(v * 100.0) / 100.0
                        ));
                    }
                }
            }
        }

        double min = 0.0, max = 0.0, avg = 0.0, current = 0.0;
        String trend = "STABLE";

        if (!allValues.isEmpty()) {
            min = allValues.stream().mapToDouble(Double::doubleValue).min().orElse(0.0);
            max = allValues.stream().mapToDouble(Double::doubleValue).max().orElse(0.0);
            avg = allValues.stream().mapToDouble(Double::doubleValue).average().orElse(0.0);
            current = allValues.get(allValues.size() - 1);

            // 简单趋势判断
            if (allValues.size() >= 3) {
                double firstHalfAvg = allValues.subList(0, allValues.size() / 2).stream().mapToDouble(Double::doubleValue).average().orElse(0.0);
                double secondHalfAvg = allValues.subList(allValues.size() / 2, allValues.size()).stream().mapToDouble(Double::doubleValue).average().orElse(0.0);
                if (max > avg * 2.5 && max > 10.0) {
                    trend = "SPIKE";
                } else if (secondHalfAvg > firstHalfAvg * 1.3) {
                    trend = "INCREASING";
                } else if (secondHalfAvg < firstHalfAvg * 0.7) {
                    trend = "DECREASING";
                }
            }
        }

        return MetricSeriesSummary.builder()
                .metricName(resolved.getMetricKey())
                .metricAlias(resolved.getMetricAlias())
                .unit(resolved.getUnit())
                .serviceName(serviceName)
                .namespace(namespace)
                .min(Math.round(min * 100.0) / 100.0)
                .max(Math.round(max * 100.0) / 100.0)
                .avg(Math.round(avg * 100.0) / 100.0)
                .current(Math.round(current * 100.0) / 100.0)
                .trend(trend)
                .sampledPoints(sampled)
                .build();
    }
}
