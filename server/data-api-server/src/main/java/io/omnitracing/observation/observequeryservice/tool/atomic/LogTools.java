package io.omnitracing.observation.observequeryservice.tool.atomic;

import io.omnitracing.observation.core.model.log.LogDataResp;
import io.omnitracing.observation.observequeryservice.model.log.FieldFilter;
import io.omnitracing.observation.observequeryservice.model.log.FilterGroup;
import io.omnitracing.observation.observequeryservice.model.log.FilterOperator;
import io.omnitracing.observation.observequeryservice.model.log.LogicalOperator;
import io.omnitracing.observation.observequeryservice.model.log.LogStructuredQueryRequest;
import io.omnitracing.observation.observequeryservice.service.LogService;
import io.omnitracing.observation.observequeryservice.tool.dto.log.LogQueryResult;
import io.omnitracing.observation.observequeryservice.tool.support.LogQueryBuilder;
import io.omnitracing.observation.observequeryservice.tool.support.McpMarkdownFormatter;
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
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * VictoriaLogs 受控日志检索工具（L1 Log Tools）
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LogTools {

    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter
            .ofPattern("yyyy-MM-dd HH:mm:ss")
            .withZone(ZoneId.of("Asia/Shanghai"));

    private final LogService logService;
    private final TimeRangeParser timeRangeParser;
    private final QuerySafetyValidator querySafetyValidator;

    @McpTool(name = "query_logs", description = "在受控环境下检索业务与异常日志，支持查询表达式以及 trace_id、节点 IP、自定义标签等精确过滤")
    public String queryLogs(
            @McpToolParam(description = "服务名称，未指定 traceId 时必填，如 order-service；当指定 traceId 跨服务排障时可选", required = false) String serviceName,
            @McpToolParam(description = "命名空间/环境，必填，如 prod/test", required = true) String namespace,
            @McpToolParam(description = "日志查询表达式或短语检索（如 Exception、_msg:\"code:200\" AND _msg:\"下单\"，可选）", required = false) String query,
            @McpToolParam(description = "链路追踪 Trace ID 精确过滤（强唯一性，支持跨服务或单服务链路日志穿透）", required = false) String traceId,
            @McpToolParam(description = "实例节点 IP 或 Instance ID 精确过滤（用于定位单机/单 Pod 故障）", required = false) String instanceId,
            @McpToolParam(description = "自定义精确匹配标签 Map，如 {\"http.route\": \"/api/order\"}、{\"rpc.method\": \"getUser\"}", required = false) Map<String, String> tags,
            @McpToolParam(description = "日志级别，排障通常指定为 ERROR 或 WARN，可选", required = false) String logLevel,
            @McpToolParam(description = "相对时间跨度，如 15m/30m/1h，单次最大限制 2 小时，默认 30m", required = false) String duration,
            @McpToolParam(description = "起始秒级时间戳，可选", required = false) Long startTime,
            @McpToolParam(description = "结束秒级时间戳，可选", required = false) Long endTime,
            @McpToolParam(description = "返回条数限制，默认 20，最大限制 100", required = false) Integer limit) {

        TimeRange timeRange = timeRangeParser.parse(
                (duration == null || duration.trim().isEmpty()) ? "30m" : duration,
                startTime, endTime);

        ValidationResult validation = querySafetyValidator.validateLogQuery(serviceName, namespace, traceId, timeRange, limit);
        if (!validation.isValid()) {
            return McpMarkdownFormatter.renderRejected(validation.getReason(), validation.getSuggestion());
        }

        int clampedLimit = validation.getClampedLimit();

        List<FieldFilter> filters = new ArrayList<>();
        if (traceId != null && !traceId.trim().isEmpty()) {
            filters.add(FieldFilter.builder().field("trace_id").operator(FilterOperator.EQUALS).value(traceId.trim()).build());
        }
        if (logLevel != null && !logLevel.trim().isEmpty()) {
            filters.add(FieldFilter.builder().field("severity").operator(FilterOperator.EQUALS).value(logLevel.trim().toUpperCase()).build());
        }
        if (tags != null && !tags.isEmpty()) {
            for (Map.Entry<String, String> entry : tags.entrySet()) {
                if (entry.getKey() != null && !entry.getKey().trim().isEmpty() && entry.getValue() != null) {
                    filters.add(FieldFilter.builder().field(entry.getKey().trim()).operator(FilterOperator.EQUALS).value(entry.getValue().trim()).build());
                }
            }
        }

        FilterGroup filterGroup = filters.isEmpty() ? null : FilterGroup.builder().logical(LogicalOperator.AND).filters(filters).build();

        LogStructuredQueryRequest request = LogStructuredQueryRequest.builder()
                .serviceName(serviceName != null && !serviceName.trim().isEmpty() ? serviceName.trim() : null)
                .namespace(namespace.trim())
                .instanceId(instanceId != null && !instanceId.trim().isEmpty() ? instanceId.trim() : null)
                .query(query != null && !query.trim().isEmpty() ? query.trim() : null)
                .filterGroup(filterGroup)
                .start(timeRange.getStartTime() * 1000L)
                .end(timeRange.getEndTime() * 1000L)
                .limit(clampedLimit)
                .sortType(1)
                .build();

        try {
            List<LogDataResp> logRespList = logService.queryLogsStructured(request);
            if (logRespList == null || logRespList.isEmpty()) {
                String targetDesc = (serviceName != null && !serviceName.trim().isEmpty())
                        ? String.format("服务 '%s' (namespace='%s')", serviceName, namespace)
                        : String.format("Trace '%s' (namespace='%s')", traceId, namespace);
                return McpMarkdownFormatter.renderEmpty(
                        String.format("在%s最近时间段内未检索到匹配的日志", targetDesc),
                        "可尝试扩大时间范围（如使用 duration='1h'）、清空 query 查询表达式或放宽 logLevel 级别进行重试"
                );
            }

            int count = Math.min(logRespList.size(), clampedLimit);
            List<LogDataResp> limitedList = (count < logRespList.size()) ? logRespList.subList(0, count) : logRespList;

            String targetDesc = (serviceName != null && !serviceName.trim().isEmpty())
                    ? String.format("服务 '%s'", serviceName)
                    : (traceId != null ? String.format("Trace '%s'", traceId) : "集群");
            String summary = String.format("检索到%s共 %d 条日志（级别: %s, 查询: %s%s%s）",
                    targetDesc, limitedList.size(),
                    (logLevel != null && !logLevel.isEmpty() ? logLevel : "ALL"),
                    (query != null && !query.isEmpty() ? query : "无"),
                    (traceId != null ? ", Trace: " + traceId : ""),
                    (instanceId != null ? ", 节点: " + instanceId : ""));

            LogQueryResult resultData = LogQueryResult.builder()
                    .serviceName(serviceName != null ? serviceName.trim() : null)
                    .namespace(namespace.trim())
                    .totalReturned(limitedList.size())
                    .querySummary(summary)
                    .logs(limitedList)
                    .build();

            return McpMarkdownFormatter.renderLogQueryResult(resultData);
        } catch (Exception e) {
            log.error("日志检索异常: serviceName={}, namespace={}, traceId={}", serviceName, namespace, traceId, e);
            return McpMarkdownFormatter.renderError("日志存储查询异常: " + e.getMessage(), "请检查后端日志服务连通性或缩小查询范围");
        }
    }

    public String queryLogs(
            String serviceName, String namespace, String query, String logLevel,
            String duration, Long startTime, Long endTime, Integer limit) {
        return queryLogs(serviceName, namespace, query, null, null, null, logLevel, duration, startTime, endTime, limit);
    }
}
