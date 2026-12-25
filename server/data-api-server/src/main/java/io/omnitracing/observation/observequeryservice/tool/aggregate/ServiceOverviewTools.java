package io.omnitracing.observation.observequeryservice.tool.aggregate;

import io.omnitracing.observation.core.model.log.LogDataResp;
import io.omnitracing.observation.observequeryservice.model.log.LogQueryRequest;
import io.omnitracing.observation.observequeryservice.model.metric.LabelFilter;
import io.omnitracing.observation.observequeryservice.model.metric.MetricSeries;
import io.omnitracing.observation.observequeryservice.model.metric.MetricSeriesData;
import io.omnitracing.observation.observequeryservice.model.metric.MetricSeriesQueryRequest;
import io.omnitracing.observation.observequeryservice.model.topology.TopologyNodeQueryRequest;
import io.omnitracing.observation.observequeryservice.service.LogService;
import io.omnitracing.observation.observequeryservice.service.MetricService;
import io.omnitracing.observation.observequeryservice.service.TopologyService;
import io.omnitracing.observation.observequeryservice.tool.dto.aggregate.ServiceOverviewResult;
import io.omnitracing.observation.observequeryservice.tool.dto.log.LogQueryResult;
import io.omnitracing.observation.observequeryservice.tool.dto.metric.MetricSeriesSummary;
import io.omnitracing.observation.observequeryservice.tool.dto.topology.TopologyResult;
import io.omnitracing.observation.observequeryservice.tool.support.*;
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
 * 服务全景综合巡检复合工具（L2 Scenario-Aggregated Tools）
 * 一键跨信号聚合黄金指标、最新异常日志、近期变更上线与拓扑依赖，直接生成高密度 Markdown 全景体检报告
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ServiceOverviewTools {

    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter
            .ofPattern("yyyy-MM-dd HH:mm:ss")
            .withZone(ZoneId.of("Asia/Shanghai"));

    private final MetricService metricService;
    private final MetricAliasResolver metricAliasResolver;
    private final LogService logService;
    private final LogQueryBuilder logQueryBuilder;
    private final TopologyService topologyService;
    private final TimeRangeParser timeRangeParser;
    private final QuerySafetyValidator querySafetyValidator;

    @McpTool(name = "inspect_service_overview", description = "服务全景综合巡检工具：一键跨信号聚合黄金指标状态、最新 Top 异常日志、近期发布与配置变更事件及上下游拓扑依赖，直接输出 Markdown 体检看板，大幅压缩排障轮数")
    public String inspectServiceOverview(
            @McpToolParam(description = "服务名称，必填，如 order-service", required = true) String serviceName,
            @McpToolParam(description = "命名空间/环境，必填，如 prod/test", required = true) String namespace,
            @McpToolParam(description = "时间跨度，如 30m/1h，默认 1h", required = false) String duration) {

        ValidationResult validation = querySafetyValidator.validateServiceAndNamespace(serviceName, namespace);
        if (!validation.isValid()) {
            return McpMarkdownFormatter.renderRejected(validation.getReason(), validation.getSuggestion());
        }

        String safeDuration = (duration == null || duration.trim().isEmpty()) ? "1h" : duration.trim();
        TimeRange timeRange = timeRangeParser.parse(safeDuration, null, null);

        Map<String, MetricSeriesSummary> goldenMetrics = new LinkedHashMap<>();
        List<LogDataResp> errorLogs = new ArrayList<>();
        List<Object> changeEvents = new ArrayList<>();
        TopologyResult topology = null;

        String healthStatus = "HEALTHY";

        // 1. 巡检黄金指标（CPU, 错误率, 耗时, QPS）
        List<String> metricsToCheck = List.of("cpu", "error_rate", "latency", "qps");
        for (String mName : metricsToCheck) {
            try {
                Optional<MetricAliasResolver.ResolvedMetric> resolvedOpt = metricAliasResolver.resolve(mName, "");
                if (resolvedOpt.isPresent()) {
                    MetricAliasResolver.ResolvedMetric resolved = resolvedOpt.get();
                    MetricSeriesQueryRequest req = MetricSeriesQueryRequest.builder()
                            .metricGroupId(resolved.getMetricGroupId())
                            .metricId(resolved.getMetricId())
                            .namespace(namespace.trim())
                            .startTime(timeRange.getStartTime())
                            .endTime(timeRange.getEndTime())
                            .step(60)
                            .labelFilters(Collections.singletonList(new LabelFilter("service_name", "=", Collections.singletonList(serviceName.trim()))))
                            .build();

                    MetricSeriesData data = metricService.queryMetricSeries(req);
                    if (data != null && data.getMetricSeries() != null && !data.getMetricSeries().isEmpty()) {
                        MetricSeriesSummary summary = buildSeriesSummary(data, resolved, serviceName, namespace);
                        goldenMetrics.put(mName, summary);
                        if ("error_rate".equals(mName) && summary.getMax() > 5.0) {
                            healthStatus = "CRITICAL";
                        }
                        if ("cpu".equals(mName) && summary.getMax() > 80.0 && !"CRITICAL".equals(healthStatus)) {
                            healthStatus = "WARNING";
                        }
                    }
                }
            } catch (Exception e) {
                log.warn("全景巡检获取指标 {} 失败: {}", mName, e.getMessage());
            }
        }

        // 2. 检索最新高危异常日志 (TOP 5)
        try {
            String logQuery = logQueryBuilder.buildQuery(serviceName.trim(), namespace.trim(), null, "ERROR");
            LogQueryRequest logReq = LogQueryRequest.builder()
                    .query(logQuery)
                    .start(timeRange.getStartTime() * 1000L) // 毫秒级时间戳，匹配 observe-data-server
                    .end(timeRange.getEndTime() * 1000L)
                    .limit(5)
                    .sortType(1)
                    .build();

            List<LogDataResp> logRespList = logService.queryLogs(logReq);
            if (logRespList != null) {
                for (LogDataResp resp : logRespList) {
                    if (resp == null) continue;
                    errorLogs.add(resp);
                    if (errorLogs.size() >= 5) break;
                }
            }
            if (!errorLogs.isEmpty() && !"CRITICAL".equals(healthStatus)) {
                healthStatus = "WARNING";
            }
        } catch (Exception e) {
            log.warn("全景巡检获取异常日志失败: {}", e.getMessage());
        }

        // 3. 关联变更事件已随 CloudCenter CMDB 铲除而移除 (D-08)

        // 4. 依赖拓扑关联
        try {
            TopologyNodeQueryRequest topoReq = TopologyNodeQueryRequest.builder()
                    .serviceName(serviceName.trim())
                    .namespace(namespace.trim())
                    .build();

            Object up = topologyService.queryApplicationUpstreamNodes(topoReq);
            Object down = topologyService.queryApplicationDownstreamNodes(topoReq);

            List<Object> upList = (up instanceof List) ? (List<Object>) up : (up != null ? Collections.singletonList(up) : Collections.emptyList());
            List<Object> downList = (down instanceof List) ? (List<Object>) down : (down != null ? Collections.singletonList(down) : Collections.emptyList());

            topology = TopologyResult.builder()
                    .serviceName(serviceName)
                    .namespace(namespace)
                    .upstreamNodes(upList)
                    .downstreamNodes(downList)
                    .build();
        } catch (Exception e) {
            log.warn("全景巡检获取依赖拓扑失败: {}", e.getMessage());
        }

        StringBuilder summaryText = new StringBuilder();
        summaryText.append(String.format("- **健康度判定**: `%s`\n", healthStatus));
        summaryText.append(String.format("- **黄金指标巡检**: 成功获取 %d 项指标表现。\n", goldenMetrics.size()));
        summaryText.append(String.format("- **最新异常日志**: 发现 %d 条 ERROR 日志。\n", errorLogs.size()));
        summaryText.append(String.format("- **近期变更上线**: 发现 %d 项变更/发布事件。\n", changeEvents.size()));
        if (topology != null) {
            int upSize = topology.getUpstreamNodes() != null ? topology.getUpstreamNodes().size() : 0;
            int downSize = topology.getDownstreamNodes() != null ? topology.getDownstreamNodes().size() : 0;
            summaryText.append(String.format("- **拓扑依赖**: 上游服务 %d 个，下游依赖服务 %d 个。\n",
                    upSize, downSize));
        }

        ServiceOverviewResult result = ServiceOverviewResult.builder()
                .serviceName(serviceName)
                .namespace(namespace)
                .duration(safeDuration)
                .healthStatus(healthStatus)
                .healthSummary(summaryText.toString())
                .goldenMetrics(goldenMetrics)
                .recentErrorLogs(errorLogs)
                .recentChangeEvents(changeEvents)
                .topology(topology)
                .build();

        return McpMarkdownFormatter.renderServiceOverview(result);
    }

    private MetricSeriesSummary buildSeriesSummary(MetricSeriesData seriesData, MetricAliasResolver.ResolvedMetric resolved,
                                                   String serviceName, String namespace) {
        List<Double> allValues = new ArrayList<>();
        List<MetricSeriesSummary.SampledPoint> sampled = new ArrayList<>();

        if (seriesData.getMetricSeries() != null) {
            for (MetricSeries s : seriesData.getMetricSeries()) {
                if (s.getValues() != null) {
                    for (Double val : s.getValues()) {
                        if (val != null) {
                            allValues.add(val);
                        }
                    }
                }
            }
        }

        if (allValues.isEmpty()) {
            allValues.add(0.0);
        }

        double min = allValues.stream().min(Double::compare).orElse(0.0);
        double max = allValues.stream().max(Double::compare).orElse(0.0);
        double avg = allValues.stream().mapToDouble(Double::doubleValue).average().orElse(0.0);
        double current = allValues.get(allValues.size() - 1);

        String trend = "STABLE";
        if (max > avg * 1.5 && max > 1.0) {
            trend = "SPIKE";
        } else if (current > allValues.get(0) * 1.2) {
            trend = "INCREASING";
        } else if (current < allValues.get(0) * 0.8) {
            trend = "DECREASING";
        }

        return MetricSeriesSummary.builder()
                .metricName(resolved.getMetricKey())
                .metricAlias(resolved.getMetricAlias())
                .unit(resolved.getUnit())
                .serviceName(serviceName)
                .namespace(namespace)
                .min(min)
                .max(max)
                .avg(avg)
                .current(current)
                .trend(trend)
                .sampledPoints(sampled)
                .build();
    }

    private String formatTimestamp(String timeStr) {
        if (timeStr == null || timeStr.trim().isEmpty()) {
            return "-";
        }
        try {
            long val = Long.parseLong(timeStr.trim());
            long millis = (val > 100_000_000_000_000L) ? val / 1_000_000L : val;
            return TIME_FORMATTER.format(Instant.ofEpochMilli(millis));
        } catch (Exception e) {
            return timeStr;
        }
    }
}
