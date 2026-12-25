package io.omnitracing.observation.observequeryservice.tool.support;

import io.omnitracing.observation.core.model.log.LogDataResp;
import io.omnitracing.observation.core.model.trace.TraceDetail;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 将前端日志转换为 Jaeger UI 格式的 TraceDetail。
 * 层级：session -> view -> action，其他日志按 tags.view.id / tags.action.id 归属。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class FrontendTraceConverter {

    private static final String PROCESS_ID = "p1";

    private final ObjectMapper objectMapper;

    public TraceDetail convert(List<LogDataResp> logData, String sessionId) {
        TraceDetail emptyTrace = emptyTrace(sessionId);
        if (logData == null || logData.isEmpty()) {
            return emptyTrace;
        }

        List<FrontendLogItem> logItems = new ArrayList<>();
        for (LogDataResp resp : logData) {
            FrontendLogItem item = toLogItem(resp);
            if (item != null) {
                logItems.add(item);
            }
        }
        if (logItems.isEmpty()) {
            return emptyTrace;
        }
        logItems.sort(Comparator.comparing(item -> item.time == null ? "" : item.time));

        List<FrontendLogItem> sessionItems = new ArrayList<>();
        List<FrontendLogItem> viewItems = new ArrayList<>();
        List<FrontendLogItem> actionItems = new ArrayList<>();
        List<FrontendLogItem> otherItems = new ArrayList<>();
        for (FrontendLogItem item : logItems) {
            if (!"session".equals(item.scopeName)) {
                otherItems.add(item);
                continue;
            }
            switch (item.tagString("session_type")) {
                case "session" -> sessionItems.add(item);
                case "view" -> viewItems.add(item);
                case "action" -> actionItems.add(item);
                default -> otherItems.add(item);
            }
        }

        long firstTimeMicros = parseTimeToMicros(logItems.get(0).time);
        long lastTimeMicros = parseTimeToMicros(logItems.get(logItems.size() - 1).time);
        List<Map<String, Object>> spans = new ArrayList<>();

        Map<String, Object> sessionRaw = sessionItems.isEmpty() ? Map.of() : sessionItems.get(0).raw;
        long sessionDuration = lastTimeMicros - firstTimeMicros;
        if (sessionDuration == 0) {
            sessionDuration = 1000L;
        }
        spans.add(newSpan(sessionId, sessionId, null, "SESSION", firstTimeMicros, sessionDuration, sessionRaw));

        Map<String, FrontendViewInfo> viewMap = buildViewMapAndSpans(viewItems, sessionId, lastTimeMicros, spans);

        Map<String, FrontendActionInfo> actionMap = buildActionMap(actionItems);
        List<FrontendActionInfo> sortedActions = new ArrayList<>(actionMap.values());
        sortedActions.sort(Comparator.comparingLong(action -> action.startTime));
        for (FrontendActionInfo action : sortedActions) {
            long duration = action.endTime - action.startTime;
            if (duration == 0) {
                duration = 1000L;
            }
            String parentSpanId = sessionId;
            if (action.viewId != null && !action.viewId.isEmpty() && viewMap.containsKey(action.viewId)) {
                parentSpanId = action.viewId;
            }
            String operationName = "ACTION: " + action.actionType + " " + action.name;
            spans.add(newSpan(sessionId, action.id, parentSpanId, operationName,
                    action.startTime, duration, action.raw));
        }

        for (FrontendLogItem item : otherItems) {
            spans.add(buildSpanFromLogItem(item, sessionId, viewMap, actionMap));
        }

        String serviceName = logItems.get(0).serviceName;
        if (serviceName == null || serviceName.isEmpty()) {
            serviceName = "unknown-frontend";
        }
        Map<String, Object> process = new LinkedHashMap<>();
        process.put("serviceName", serviceName);
        process.put("tags", List.of());
        Map<String, Object> processes = new LinkedHashMap<>();
        processes.put(PROCESS_ID, process);

        return TraceDetail.builder()
                .traceID(sessionId)
                .spans(spans)
                .processes(processes)
                .warnings(new ArrayList<>())
                .build();
    }

    private TraceDetail emptyTrace(String sessionId) {
        return TraceDetail.builder()
                .traceID(sessionId)
                .spans(new ArrayList<>())
                .processes(new LinkedHashMap<>())
                .warnings(new ArrayList<>())
                .build();
    }

    private FrontendLogItem toLogItem(LogDataResp resp) {
        Map<String, Object> raw = resp == null ? null : resp.getLog();
        if (raw == null) {
            return null;
        }
        FrontendLogItem item = new FrontendLogItem();
        item.raw = raw;
        item.spanId = stringValue(raw.get("span_id"));
        item.time = stringValue(raw.get("_time"));
        item.msg = stringValue(raw.get("_msg"));
        item.scopeName = stringValue(raw.get("scope.name"));
        item.serviceName = stringValue(raw.get("service.name"));
        item.tags = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : raw.entrySet()) {
            if (entry.getKey() != null && entry.getKey().startsWith("tags.")) {
                item.tags.put(entry.getKey().substring("tags.".length()), entry.getValue());
            }
        }
        return item;
    }

    private Map<String, FrontendViewInfo> buildViewMapAndSpans(List<FrontendLogItem> viewItems,
                                                               String sessionId,
                                                               long lastTimeMicros,
                                                               List<Map<String, Object>> spans) {
        Map<String, FrontendViewInfo> viewMap = new LinkedHashMap<>();
        for (int i = 0; i < viewItems.size(); i++) {
            FrontendLogItem item = viewItems.get(i);
            String viewId = getViewId(item);
            if (viewId.isEmpty() || viewMap.containsKey(viewId)) {
                continue;
            }
            long viewStart = parseTimeToMicros(item.time);
            long viewEnd = i + 1 < viewItems.size()
                    ? parseTimeToMicros(viewItems.get(i + 1).time)
                    : lastTimeMicros;
            if (viewEnd <= viewStart) {
                viewEnd = viewStart + 1000L;
            }
            FrontendViewInfo info = new FrontendViewInfo();
            info.id = viewId;
            info.name = getViewName(item);
            info.url = getViewUrl(item);
            info.raw = item.raw;
            info.startTime = viewStart;
            info.endTime = viewEnd;
            viewMap.put(viewId, info);
        }

        for (FrontendLogItem item : viewItems) {
            String viewId = getViewId(item);
            FrontendViewInfo info = viewMap.get(viewId);
            if (info == null || info.created) {
                continue;
            }
            long duration = info.endTime - info.startTime;
            if (duration == 0) {
                duration = 1000L;
            }
            String operationName = "VIEW: " + info.name + " " + info.url;
            spans.add(newSpan(sessionId, info.id, sessionId, operationName,
                    info.startTime, duration, info.raw));
            info.created = true;
        }
        return viewMap;
    }

    private Map<String, FrontendActionInfo> buildActionMap(List<FrontendLogItem> actionItems) {
        Map<String, FrontendActionInfo> actionMap = new LinkedHashMap<>();
        for (FrontendLogItem item : actionItems) {
            String actionId = getActionId(item);
            if (actionId.isEmpty()) {
                continue;
            }
            long timeMicros = parseTimeToMicros(item.time);
            FrontendActionInfo existing = actionMap.get(actionId);
            if (existing != null) {
                if (timeMicros < existing.startTime) {
                    existing.startTime = timeMicros;
                }
                if (timeMicros > existing.endTime) {
                    existing.endTime = timeMicros;
                }
                continue;
            }
            FrontendActionInfo info = new FrontendActionInfo();
            info.id = actionId;
            info.name = getActionName(item);
            info.actionType = getActionType(item);
            info.targetName = getActionTargetName(item);
            info.viewId = getViewId(item);
            info.raw = item.raw;
            info.startTime = timeMicros;
            info.endTime = timeMicros;
            actionMap.put(actionId, info);
        }
        return actionMap;
    }

    private Map<String, Object> buildSpanFromLogItem(FrontendLogItem item,
                                                     String sessionId,
                                                     Map<String, FrontendViewInfo> viewMap,
                                                     Map<String, FrontendActionInfo> actionMap) {
        long duration = item.tagInt64("duration") * 1000L;
        if (duration <= 0) {
            duration = 1000L;
        }
        String parentSpanId = determineParentSpanId(item, sessionId, viewMap, actionMap);
        String operationName = item.scopeName + ": " + item.msg;
        return newSpan(sessionId, item.spanId, parentSpanId, operationName,
                parseTimeToMicros(item.time), duration, item.raw);
    }

    private String determineParentSpanId(FrontendLogItem item,
                                         String sessionId,
                                         Map<String, FrontendViewInfo> viewMap,
                                         Map<String, FrontendActionInfo> actionMap) {
        String actionId = getActionId(item);
        if (!actionId.isEmpty() && actionMap.containsKey(actionId)) {
            return actionId;
        }
        String viewId = getViewId(item);
        if (!viewId.isEmpty() && viewMap.containsKey(viewId)) {
            return viewId;
        }
        return sessionId;
    }

    private Map<String, Object> newSpan(String traceId,
                                        String spanId,
                                        String parentSpanId,
                                        String operationName,
                                        long startTime,
                                        long duration,
                                        Map<String, Object> raw) {
        Map<String, Object> span = new LinkedHashMap<>();
        span.put("traceID", traceId);
        span.put("spanID", spanId);
        if (parentSpanId != null && !parentSpanId.isEmpty()) {
            Map<String, Object> reference = new LinkedHashMap<>();
            reference.put("refType", "CHILD_OF");
            reference.put("traceID", traceId);
            reference.put("spanID", parentSpanId);
            span.put("references", List.of(reference));
        }
        span.put("operationName", operationName);
        span.put("startTime", startTime);
        span.put("duration", duration);
        span.put("tags", rawToKeyValues(raw));
        span.put("processID", PROCESS_ID);
        return span;
    }

    private List<Map<String, Object>> rawToKeyValues(Map<String, Object> raw) {
        if (raw == null || raw.isEmpty()) {
            return List.of();
        }
        List<Map<String, Object>> tags = new ArrayList<>(raw.size());
        for (Map.Entry<String, Object> entry : raw.entrySet()) {
            Object value = entry.getValue();
            String stringValue;
            if (value == null) {
                stringValue = "";
            } else if (value instanceof String str) {
                stringValue = str;
            } else {
                try {
                    stringValue = objectMapper.writeValueAsString(value);
                } catch (Exception e) {
                    stringValue = String.valueOf(value);
                }
            }
            Map<String, Object> keyValue = new LinkedHashMap<>();
            keyValue.put("key", entry.getKey());
            keyValue.put("type", "string");
            keyValue.put("value", stringValue);
            tags.add(keyValue);
        }
        return tags;
    }

    private String getViewId(FrontendLogItem item) {
        return stringFromMap(parseTagJSON(item, "view"), "id");
    }

    private String getViewUrl(FrontendLogItem item) {
        return stringFromMap(parseTagJSON(item, "view"), "view_url");
    }

    private String getViewName(FrontendLogItem item) {
        return stringFromMap(parseTagJSON(item, "view"), "view_name");
    }

    private String getActionId(FrontendLogItem item) {
        return getActionField(item, "id");
    }

    private String getActionName(FrontendLogItem item) {
        return getActionField(item, "action_name");
    }

    private String getActionType(FrontendLogItem item) {
        return getActionField(item, "action_type");
    }

    private String getActionTargetName(FrontendLogItem item) {
        return getActionField(item, "action_target_name");
    }

    private String getActionField(FrontendLogItem item, String field) {
        return stringFromMap(parseTagJSON(item, "action"), field);
    }

    private Map<String, Object> parseTagJSON(FrontendLogItem item, String tagKey) {
        String raw = item.tagString(tagKey);
        if (raw.isEmpty()) {
            return null;
        }
        try {
            Object parsed = objectMapper.readValue(raw, Object.class);
            if (parsed instanceof Map<?, ?> map) {
                Map<String, Object> result = new LinkedHashMap<>();
                for (Map.Entry<?, ?> entry : map.entrySet()) {
                    result.put(String.valueOf(entry.getKey()), entry.getValue());
                }
                return result;
            }
        } catch (Exception e) {
            log.warn("解析前端日志 tags.{} JSON 失败, spanId={}, raw={}", tagKey, item.spanId, raw, e);
            return null;
        }
        return null;
    }

    private String stringFromMap(Map<String, Object> map, String key) {
        if (map == null) {
            return "";
        }
        return stringValue(map.get(key));
    }

    private long parseTimeToMicros(String timeStr) {
        if (timeStr == null || timeStr.isEmpty()) {
            return 0L;
        }
        try {
            return Long.parseLong(timeStr) * 1000L;
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    private static String stringValue(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static class FrontendLogItem {
        private Map<String, Object> raw;
        private Map<String, Object> tags;
        private String spanId;
        private String time;
        private String msg;
        private String scopeName;
        private String serviceName;

        private String tagString(String key) {
            return tags == null ? "" : stringValue(tags.get(key));
        }

        private long tagInt64(String key) {
            if (tags == null) {
                return 0L;
            }
            Object value = tags.get(key);
            if (value == null) {
                return 0L;
            }
            if (value instanceof Number number) {
                return number.longValue();
            }
            try {
                return Long.parseLong(String.valueOf(value));
            } catch (NumberFormatException e) {
                return 0L;
            }
        }
    }

    private static class FrontendViewInfo {
        private String id;
        private String name;
        private String url;
        private Map<String, Object> raw;
        private boolean created;
        private long startTime;
        private long endTime;
    }

    private static class FrontendActionInfo {
        private String id;
        private String name;
        private String actionType;
        private String targetName;
        private String viewId;
        private Map<String, Object> raw;
        private long startTime;
        private long endTime;
    }
}
