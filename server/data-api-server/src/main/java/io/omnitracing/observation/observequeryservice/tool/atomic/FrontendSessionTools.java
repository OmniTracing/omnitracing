package io.omnitracing.observation.observequeryservice.tool.atomic;

import io.omnitracing.observation.core.model.log.LogDataResp;
import io.omnitracing.observation.core.model.trace.TraceDetail;
import io.omnitracing.observation.observequeryservice.model.log.LogQueryRequest;
import io.omnitracing.observation.observequeryservice.service.FrontendTraceService;
import io.omnitracing.observation.observequeryservice.service.LogService;
import io.omnitracing.observation.observequeryservice.tool.support.FrontendMcpSupport;
import io.omnitracing.observation.observequeryservice.tool.support.McpMarkdownFormatter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/**
 * 前端 session MCP 工具，逻辑对齐 frontend-mcp/src/mcp/tools/sessions.ts。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class FrontendSessionTools {

    private static final int DEFAULT_ERROR_TIMELINE_LIMIT = 20;
    private static final int MAX_ERROR_TIMELINE_LIMIT = 200;
    private static final int MAX_VIEW_SUMMARY = 50;
    private static final int DEFAULT_LOG_LIMIT = 500;
    private static final int MAX_LOG_LIMIT = 5000;
    private static final Set<String> ERROR_CATEGORIES = Set.of(
            "api_error", "resource_error", "js_or_runtime_error");

    private final FrontendTraceService frontendTraceService;
    private final LogService logService;
    private final ObjectMapper objectMapper;

    @McpTool(name = "query_frontend_session_detail",
            description = "按 traceId/sessionId 查询前端 Trace 详情，返回完整 spans/processes")
    public String queryFrontendSessionDetail(
            @McpToolParam(description = "命名空间，默认 prod", required = false) String namespace,
            @McpToolParam(description = "前端 session id，即 trace_id", required = true) String sessionId,
            @McpToolParam(description = "起始毫秒时间戳，可选，与 end 同时提供", required = false) Long start,
            @McpToolParam(description = "结束毫秒时间戳，可选，与 start 同时提供", required = false) Long end) {
        try {
            String resolvedNamespace = resolveNamespace(namespace);
            FrontendMcpSupport.requireSafeIdentifier("sessionId", sessionId);
            validateOptionalRange(start, end);

            TraceDetail detail = frontendTraceService.getTraceData(resolvedNamespace, null, sessionId, start, end);
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("namespace", resolvedNamespace);
            payload.put("sessionId", sessionId);
            payload.put("start", start);
            payload.put("end", end);
            payload.put("detail", detail);
            return toJson(payload);
        } catch (IllegalArgumentException e) {
            return McpMarkdownFormatter.renderRejected(e.getMessage(), "请修正查询参数后重试");
        } catch (Exception e) {
            log.error("query_frontend_session_detail 执行失败", e);
            return McpMarkdownFormatter.renderError(e.getMessage(), "请确认前端 trace 服务可用");
        }
    }

    @McpTool(name = "summarize_frontend_session",
            description = "汇总单个前端 session 的排查证据：trace 结构摘要、采样日志分类计数、错误信号和错误时间线")
    public String summarizeFrontendSession(
            @McpToolParam(description = "前端服务名，必填", required = true) String service,
            @McpToolParam(description = "命名空间，默认 prod", required = false) String namespace,
            @McpToolParam(description = "前端 session id，即 trace_id", required = true) String sessionId,
            @McpToolParam(description = "起始毫秒时间戳，必填", required = true) Long start,
            @McpToolParam(description = "结束毫秒时间戳，必填", required = true) Long end,
            @McpToolParam(description = "采样日志条数，默认 500，最大 5000", required = false) Integer logLimit,
            @McpToolParam(description = "日志排序方式，默认 0", required = false) Integer sortType,
            @McpToolParam(description = "错误时间线条目上限，默认 20，最大 200", required = false) Integer timelineLimit) {
        try {
            String resolvedNamespace = resolveNamespace(namespace);
            FrontendMcpSupport.requireSafeIdentifier("service", service);
            FrontendMcpSupport.requireSafeIdentifier("sessionId", sessionId);
            FrontendMcpSupport.ensureRange(start, end);
            int resolvedLogLimit = validateLimit(logLimit, DEFAULT_LOG_LIMIT, MAX_LOG_LIMIT, "logLimit");
            int resolvedTimelineLimit = validateLimit(
                    timelineLimit, DEFAULT_ERROR_TIMELINE_LIMIT, MAX_ERROR_TIMELINE_LIMIT, "timelineLimit");

            String scopedQuery = FrontendMcpSupport.buildScopedLogQuery(
                    service, resolvedNamespace, "tags.session.id:" + sessionId);

            CompletableFuture<TraceDetail> detailFuture = CompletableFuture.supplyAsync(
                    () -> frontendTraceService.getTraceData(
                            resolvedNamespace, service, sessionId, start, end));
            CompletableFuture<List<LogDataResp>> logsFuture = CompletableFuture.supplyAsync(
                    () -> logService.queryLogs(LogQueryRequest.builder()
                            .query(scopedQuery)
                            .start(start)
                            .end(end)
                            .limit(resolvedLogLimit)
                            .offset(0)
                            .sortType(sortType == null ? 0 : sortType)
                            .build()));

            TraceDetail detail = detailFuture.join();
            List<LogDataResp> logResponses = logsFuture.join();
            List<Map<String, Object>> logs = new ArrayList<>();
            for (LogDataResp item : logResponses) {
                logs.add(FrontendMcpSupport.flattenLog(item));
            }
            logs.sort(Comparator.comparingLong(FrontendMcpSupport::logTime));

            List<Map<String, Object>> errorLogs = new ArrayList<>();
            for (Map<String, Object> log : logs) {
                if (ERROR_CATEGORIES.contains(FrontendMcpSupport.classifyLog(log))) {
                    errorLogs.add(log);
                }
            }
            List<Map<String, Object>> timeline = new ArrayList<>();
            for (Map<String, Object> log : errorLogs.subList(0, Math.min(errorLogs.size(), resolvedTimelineLimit))) {
                timeline.add(FrontendMcpSupport.toEvidence(log));
            }

            Map<String, Object> sampling = new LinkedHashMap<>();
            sampling.put("logLimit", resolvedLogLimit);
            sampling.put("returnedLogs", logs.size());
            sampling.put("hasMore", logResponses.isEmpty() ? false : logResponses.get(logResponses.size() - 1).isHasMore());
            sampling.put("note", "logCounts / signals 仅覆盖采样日志，不代表全量");

            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("scope", scope(service, resolvedNamespace));
            payload.put("sessionId", sessionId);
            payload.put("start", start);
            payload.put("end", end);
            payload.put("logQuery", scopedQuery);
            payload.put("sampling", sampling);
            payload.put("spans", summarizeSpans(detail));
            payload.put("logCounts", FrontendMcpSupport.summarizeLogs(logs).get("counts"));
            payload.put("signals", FrontendMcpSupport.collectSignals(logs));
            payload.put("errorTimeline", timeline);
            payload.put("errorTimelineTruncated", errorLogs.size() > timeline.size());
            payload.put("errorLogTotal", errorLogs.size());
            return toJson(payload);
        } catch (IllegalArgumentException e) {
            return McpMarkdownFormatter.renderRejected(e.getMessage(), "请修正查询参数后重试");
        } catch (Exception e) {
            log.error("summarize_frontend_session 执行失败", e);
            return McpMarkdownFormatter.renderError(e.getMessage(), "请确认前端 trace 和日志服务可用");
        }
    }

    private Map<String, Object> summarizeSpans(TraceDetail detail) {
        List<Map<String, Object>> spans = detail == null || detail.getSpans() == null
                ? List.of() : detail.getSpans();
        List<Map<String, Object>> views = new ArrayList<>();
        int viewCount = 0;
        int actionCount = 0;
        int errorSpans = 0;

        for (Map<String, Object> span : spans) {
            String sessionType = asString(spanTag(span, "session_type"));
            if ("view".equals(sessionType)) {
                viewCount++;
                if (views.size() < MAX_VIEW_SUMMARY) {
                    Map<String, Object> view = new LinkedHashMap<>();
                    view.put("name", span.get("operationName"));
                    view.put("startTime", span.get("startTime"));
                    view.put("durationMs", durationMillis(span.get("duration")));
                    views.add(view);
                }
            } else if ("action".equals(sessionType)) {
                actionCount++;
            }

            Object errorTag = spanTag(span, "error");
            if (Boolean.TRUE.equals(errorTag) || "true".equals(asString(errorTag))) {
                errorSpans++;
            }
        }

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("traceID", detail == null ? null : detail.getTraceId());
        summary.put("totalSpans", spans.size());
        summary.put("viewCount", viewCount);
        summary.put("actionCount", actionCount);
        summary.put("errorSpans", errorSpans);
        summary.put("views", views);
        return summary;
    }

    private Object spanTag(Map<String, Object> span, String key) {
        Object tags = span.get("tags");
        if (!(tags instanceof List<?> list)) {
            return null;
        }
        for (Object item : list) {
            if (item instanceof Map<?, ?> tag && key.equals(String.valueOf(tag.get("key")))) {
                return tag.get("value");
            }
        }
        return null;
    }

    private long durationMillis(Object duration) {
        if (duration instanceof Number number) {
            return Math.round(number.doubleValue() / 1000D);
        }
        return 0L;
    }

    private String asString(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private void validateOptionalRange(Long start, Long end) {
        if (start == null && end == null) {
            return;
        }
        if (start == null || end == null) {
            throw new IllegalArgumentException("start 与 end 必须同时提供");
        }
        FrontendMcpSupport.ensureRange(start, end);
    }

    private int validateLimit(Integer value, int defaultValue, int max, String name) {
        int resolved = value == null ? defaultValue : value;
        if (resolved <= 0 || resolved > max) {
            throw new IllegalArgumentException(name + " 必须在 1-" + max + " 之间");
        }
        return resolved;
    }

    private String resolveNamespace(String namespace) {
        String resolved = namespace == null || namespace.isBlank() ? "prod" : namespace;
        FrontendMcpSupport.requireSafeIdentifier("namespace", resolved);
        return resolved;
    }

    private Map<String, Object> scope(String service, String namespace) {
        Map<String, Object> scope = new LinkedHashMap<>();
        scope.put("service", service);
        scope.put("namespace", namespace);
        return scope;
    }

    private String toJson(Object payload) throws Exception {
        return objectMapper.writerWithDefaultPrettyPrinter().writeValueAsString(payload);
    }
}
