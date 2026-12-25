package io.omnitracing.observation.observequeryservice.tool.atomic;

import io.omnitracing.observation.core.model.trace.TraceDetail;
import io.omnitracing.observation.core.model.trace.TraceQueryResult;
import io.omnitracing.observation.observequeryservice.model.trace.TraceListQueryRequest;
import io.omnitracing.observation.observequeryservice.service.TraceService;
import io.omnitracing.observation.observequeryservice.tool.dto.trace.TraceSummary;
import io.omnitracing.observation.observequeryservice.tool.support.McpMarkdownFormatter;
import io.omnitracing.observation.observequeryservice.tool.support.QuerySafetyValidator;
import io.omnitracing.observation.observequeryservice.tool.support.TimeRange;
import io.omnitracing.observation.observequeryservice.tool.support.TimeRangeParser;
import io.omnitracing.observation.observequeryservice.tool.support.TraceAnalyzer;
import io.omnitracing.observation.observequeryservice.tool.support.ValidationResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * 链路追踪原子工具（L1 Trace Tools）
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TraceTools {

    private final TraceService traceService;
    private final TraceAnalyzer traceAnalyzer;
    private final TimeRangeParser timeRangeParser;
    private final QuerySafetyValidator querySafetyValidator;
    private final ObjectMapper objectMapper;

    @McpTool(name = "query_trace_list", description = "获取指定服务在特定时间窗口内的分布式调用链列表，支持按错误链路及自定义标签（如 http_route、dubbo_interface、dubbo_method 等）进行精准过滤")
    public String queryTraceList(
            @McpToolParam(description = "微服务名称，必填，如 order-service", required = true) String serviceName,
            @McpToolParam(description = "命名空间/环境，必填，如 prod/test", required = true) String namespace,
            @McpToolParam(description = "自定义过滤标签 Map（键值对），如 {\"http_route\": \"/api/order\"}、{\"dubbo_interface\": \"com.xxx.Service\", \"dubbo_method\": \"create\"}，用于高精接口级精准检索", required = false) Map<String, String> tags,
            @McpToolParam(description = "相对时间跨度，如 15m/30m/1h，单次最大 2 小时，默认 30m", required = false) String duration,
            @McpToolParam(description = "起始时间（秒级 Unix 时间戳），可选", required = false) Long startTime,
            @McpToolParam(description = "结束时间（秒级 Unix 时间戳），可选", required = false) Long endTime,
            @McpToolParam(description = "是否只查询发生异常的链路，默认 true", required = false) Boolean onlyErrors,
            @McpToolParam(description = "返回链路条数限制，默认 10，最大 50", required = false) Integer limit) {

        TimeRange timeRange = timeRangeParser.parse(
                (duration == null || duration.trim().isEmpty()) ? "30m" : duration,
                startTime, endTime);

        ValidationResult validation = querySafetyValidator.validateTraceQuery(serviceName, namespace, timeRange, limit);
        if (!validation.isValid()) {
            return McpMarkdownFormatter.renderRejected(validation.getReason(), validation.getSuggestion());
        }

        List<TraceListQueryRequest.TagFilter> tagFilters = new ArrayList<>();
        boolean filterErrors = onlyErrors == null || Boolean.TRUE.equals(onlyErrors);
        if (filterErrors) {
            tagFilters.add(TraceListQueryRequest.TagFilter.builder()
                    .name("error")
                    .values(Collections.singletonList("true"))
                    .build());
        }
        if (tags != null && !tags.isEmpty()) {
            tags.forEach((k, v) -> {
                if (k != null && !k.trim().isEmpty() && v != null && !v.trim().isEmpty()) {
                    tagFilters.add(TraceListQueryRequest.TagFilter.builder()
                            .name(k.trim())
                            .values(Collections.singletonList(v.trim()))
                            .build());
                }
            });
        }

        TraceListQueryRequest request = TraceListQueryRequest.builder()
                .serviceName(serviceName.trim())
                .namespace(namespace.trim())
                .startTime(timeRange.getStartTime() * 1000L)
                .endTime(timeRange.getEndTime() * 1000L)
                .limit(validation.getClampedLimit())
                .tags(tagFilters)
                .build();

        try {
            TraceQueryResult traceList = traceService.queryTraceList(request);
            if (traceList == null || traceList.getTraces() == null || traceList.getTraces().isEmpty()) {
                return McpMarkdownFormatter.renderEmpty("未查询到匹配的链路数据", "可尝试调整时间窗口、放宽标签过滤或将 onlyErrors 设为 false 查询全部链路");
            }
            return McpMarkdownFormatter.renderTraceList(serviceName, namespace, traceList, validation.getClampedLimit());
        } catch (Exception e) {
            log.error("查询链路列表异常: serviceName={}, namespace={}", serviceName, namespace, e);
            return McpMarkdownFormatter.renderError("查询链路服务出现异常: " + e.getMessage(), "请检查服务名与命名空间是否正确");
        }
    }

    public String queryTraceList(String serviceName, String namespace, String duration, Long startTime, Long endTime, Boolean onlyErrors, Integer limit) {
        return queryTraceList(serviceName, namespace, null, duration, startTime, endTime, onlyErrors, limit);
    }

    @McpTool(name = "get_trace_detail_summary", description = "获取指定链路详情的高密度诊断摘要（自动提炼慢调用、异常 Span 及 N+1 循环插库/微循环调用特征，控制 Token 预算）")
    public String getTraceDetailSummary(
            @McpToolParam(description = "链路 ID (traceId)，必填", required = true) String traceId) {

        if (traceId == null || traceId.trim().isEmpty()) {
            return McpMarkdownFormatter.renderRejected("缺少必要参数 traceId", "请提供有效的 traceId 重新查询");
        }

        try {
            TraceDetail traceDetail = traceService.queryTraceDetail(traceId.trim());
            if (traceDetail == null) {
                return McpMarkdownFormatter.renderEmpty("未查询到 traceId=" + traceId + " 的详细数据", "请确认 traceId 是否准确或已被过期清理");
            }
            TraceSummary summary = traceAnalyzer.analyze(traceDetail);
            return McpMarkdownFormatter.renderTraceSummary(summary);
        } catch (Exception e) {
            log.error("获取链路详情分析异常: traceId={}", traceId, e);
            return McpMarkdownFormatter.renderError("链路分析异常: " + e.getMessage(), "请稍后重试或确认 traceId 是否存在");
        }
    }

    @McpTool(name = "get_trace_data", description = "获取指定链路的原始 Trace JSON 结构（完整 spans 与 processes，未经摘要裁剪）。数据量可能较大，建议优先使用 get_trace_detail_summary，仅在需要查看 Span 全量 tags/logs/references 等原始字段时调用")
    public String getTraceRawJson(
            @McpToolParam(description = "链路 ID (traceId)，必填", required = true) String traceId) {

        if (traceId == null || traceId.trim().isEmpty()) {
            return McpMarkdownFormatter.renderRejected("缺少必要参数 traceId", "请提供有效的 traceId 重新查询");
        }

        try {
            TraceDetail traceDetail = traceService.queryTraceDetail(traceId.trim());
            if (traceDetail == null) {
                return McpMarkdownFormatter.renderEmpty("未查询到 traceId=" + traceId + " 的详细数据", "请确认 traceId 是否准确或已被过期清理");
            }
            return objectMapper.writeValueAsString(traceDetail);
        } catch (Exception e) {
            log.error("获取链路原始 JSON 异常: traceId={}", traceId, e);
            return McpMarkdownFormatter.renderError("获取链路原始数据异常: " + e.getMessage(), "请稍后重试或确认 traceId 是否存在");
        }
    }
}
