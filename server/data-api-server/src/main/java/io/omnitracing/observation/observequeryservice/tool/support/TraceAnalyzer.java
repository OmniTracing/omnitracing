package io.omnitracing.observation.observequeryservice.tool.support;

import io.omnitracing.observation.core.model.trace.TraceDetail;
import io.omnitracing.observation.observequeryservice.tool.dto.trace.ErrorSpanInfo;
import io.omnitracing.observation.observequeryservice.tool.dto.trace.LoopingCallPattern;
import io.omnitracing.observation.observequeryservice.tool.dto.trace.SlowSpanInfo;
import io.omnitracing.observation.observequeryservice.tool.dto.trace.TraceSummary;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 链路追踪智能分析器：面向结构化 TraceDetail 进行诊断分析
 * - 解析 processes 字典字典映射，精准提取微服务名称（彻底消除 unknown）
 * - 建立父子 Span 树形层级（基于 references / parentSpanID），精准计算自身耗时 (Self-Time)
 * - 识别 N+1 / 微循环重复调用特征
 * - 深度提取错误与异常详情（涵盖 tags 与 logs）
 */
@Component
public class TraceAnalyzer {

    private static final int LOOP_CALL_MIN_COUNT = 5;
    private static final double LOOP_CALL_MIN_RATIO = 0.20; // 占总耗时超过 20%

    /**
     * 针对结构化 TraceDetail 对象进行分析（主入口）
     *
     * @param traceDetail 底层 observe-data-server 返回的结构化 TraceDetail
     * @return 结构化链路诊断摘要
     */
    public TraceSummary analyze(TraceDetail traceDetail) {
        if (traceDetail == null) {
            return emptySummary("unknown", "链路数据为空");
        }

        String traceId = traceDetail.getTraceId() != null ? traceDetail.getTraceId() : "unknown";
        List<Map<String, Object>> spans = traceDetail.getSpans();
        Map<String, Object> processes = traceDetail.getProcesses();

        return doAnalyze(traceId, spans, processes, true);
    }

    private TraceSummary doAnalyze(String traceId, List<Map<String, Object>> spanList,
                                   Map<String, Object> processes, boolean isJaeger) {
        if (spanList == null || spanList.isEmpty()) {
            return emptySummary(traceId, "未解析到任何 Span 节点");
        }

        // 1. 解析所有 Span 节点
        List<ParsedSpan> parsedSpans = new ArrayList<>(spanList.size());
        Map<String, ParsedSpan> spanById = new LinkedHashMap<>();
        Map<String, List<ParsedSpan>> childrenByParent = new HashMap<>();

        for (Map<String, Object> spanMap : spanList) {
            ParsedSpan ps = parseSpan(spanMap, processes, isJaeger);
            parsedSpans.add(ps);
            if (ps.spanId != null && !ps.spanId.isEmpty()) {
                spanById.put(ps.spanId, ps);
            }
        }

        // 2. 建立父子调用关系
        for (ParsedSpan ps : parsedSpans) {
            if (ps.parentSpanId != null && !ps.parentSpanId.isEmpty()) {
                childrenByParent.computeIfAbsent(ps.parentSpanId, k -> new ArrayList<>()).add(ps);
            }
        }

        // 3. 计算端到端耗时与各 Span 自身耗时 (Self-Time)
        long minStartTime = Long.MAX_VALUE;
        long maxEndTime = Long.MIN_VALUE;
        double maxSingleSpanDurationMs = 0.0;
        boolean hasMicroTimestamps = false;

        Set<String> serviceSet = new LinkedHashSet<>();

        for (ParsedSpan ps : parsedSpans) {
            if (ps.serviceName != null && !ps.serviceName.isEmpty() && !"unknown".equalsIgnoreCase(ps.serviceName)) {
                serviceSet.add(ps.serviceName);
            }
            if (ps.durationMs > maxSingleSpanDurationMs) {
                maxSingleSpanDurationMs = ps.durationMs;
            }
            if (ps.startTimeMicros > 0) {
                hasMicroTimestamps = true;
                minStartTime = Math.min(minStartTime, ps.startTimeMicros);
                maxEndTime = Math.max(maxEndTime, ps.startTimeMicros + ps.durationMicros);
            }

            // 计算自身耗时 (Self-Time = duration - 包含的直接子 Span 耗时)
            List<ParsedSpan> children = childrenByParent.getOrDefault(ps.spanId, Collections.emptyList());
            if (children.isEmpty()) {
                ps.selfTimeMs = ps.durationMs;
            } else {
                // 如果都有微秒时间戳，使用区间合并计算并集，避免并发子调用被重复扣减
                boolean allHaveTimes = ps.startTimeMicros > 0 && children.stream().allMatch(c -> c.startTimeMicros > 0);
                if (allHaveTimes) {
                    long pStart = ps.startTimeMicros;
                    long pEnd = ps.startTimeMicros + ps.durationMicros;
                    List<long[]> intervals = new ArrayList<>();
                    for (ParsedSpan c : children) {
                        long cStart = Math.max(pStart, c.startTimeMicros);
                        long cEnd = Math.min(pEnd, c.startTimeMicros + c.durationMicros);
                        if (cEnd > cStart) {
                            intervals.add(new long[]{cStart, cEnd});
                        }
                    }
                    long coveredMicros = mergeIntervals(intervals);
                    long selfMicros = Math.max(0L, ps.durationMicros - coveredMicros);
                    ps.selfTimeMs = Math.round((selfMicros / 1000.0) * 100.0) / 100.0;
                } else {
                    double childDurationSum = children.stream().mapToDouble(c -> c.durationMs).sum();
                    ps.selfTimeMs = Math.max(0.0, Math.round((ps.durationMs - childDurationSum) * 100.0) / 100.0);
                }
            }
        }

        double totalTraceDurationMs;
        if (hasMicroTimestamps && maxEndTime > minStartTime) {
            totalTraceDurationMs = Math.round(((maxEndTime - minStartTime) / 1000.0) * 100.0) / 100.0;
        } else {
            totalTraceDurationMs = Math.round(maxSingleSpanDurationMs * 100.0) / 100.0;
        }
        if (totalTraceDurationMs <= 0) {
            totalTraceDurationMs = 1.0;
        }

        // 4. 识别 N+1 / 密集微循环调用
        Map<String, List<ParsedSpan>> groupedByOp = parsedSpans.stream()
                .collect(Collectors.groupingBy(s -> s.serviceName + "###" + s.operationName));

        List<LoopingCallPattern> loopingPatterns = new ArrayList<>();
        for (Map.Entry<String, List<ParsedSpan>> entry : groupedByOp.entrySet()) {
            List<ParsedSpan> group = entry.getValue();
            int count = group.size();
            double groupTotalDuration = group.stream().mapToDouble(s -> s.durationMs).sum();
            double ratio = groupTotalDuration / totalTraceDurationMs;

            if (count >= 10 || (count >= LOOP_CALL_MIN_COUNT && ratio >= LOOP_CALL_MIN_RATIO)) {
                String[] parts = entry.getKey().split("###", 2);
                String svc = parts[0];
                String op = parts.length > 1 ? parts[1] : "unknown";
                double avgDuration = groupTotalDuration / count;

                String warning = String.format("[N+1 Warning] 服务 '%s' 在本次请求中连续循环调用 '%s' 达 %d 次，累计耗时 %.1fms (占总耗时 %.1f%%)，存在循环查库或微循环 RPC 瓶颈",
                        svc, op, count, groupTotalDuration, ratio * 100);

                loopingPatterns.add(LoopingCallPattern.builder()
                        .serviceName(svc)
                        .operationName(op)
                        .count(count)
                        .totalDurationMs(Math.round(groupTotalDuration * 10.0) / 10.0)
                        .avgDurationMs(Math.round(avgDuration * 10.0) / 10.0)
                        .percentageOfTotal(Math.round(ratio * 1000.0) / 10.0)
                        .warning(warning)
                        .build());
            }
        }

        // 5. 提取错误 Span
        List<ErrorSpanInfo> errorSpans = new ArrayList<>();
        for (ParsedSpan ps : parsedSpans) {
            if (ps.isError) {
                errorSpans.add(ErrorSpanInfo.builder()
                        .spanId(ps.spanId)
                        .serviceName(ps.serviceName)
                        .operationName(ps.operationName)
                        .durationMs(ps.durationMs)
                        .errorMessage(ps.errorMessage)
                        .errorType(ps.errorType)
                        .keyTags(ps.keyTags)
                        .build());
            }
        }

        // 6. 提取 Top 慢 Span（优先按自身耗时 selfTimeMs 降序，取 Top 3）
        List<SlowSpanInfo> slowSpans = parsedSpans.stream()
                .sorted(Comparator.comparingDouble((ParsedSpan s) -> s.selfTimeMs).reversed()
                        .thenComparing(Comparator.comparingDouble((ParsedSpan s) -> s.durationMs).reversed()))
                .limit(3)
                .map(s -> SlowSpanInfo.builder()
                        .spanId(s.spanId)
                        .serviceName(s.serviceName)
                        .operationName(s.operationName)
                        .durationMs(s.durationMs)
                        .selfTimeMs(s.selfTimeMs)
                        .build())
                .collect(Collectors.toList());

        // 7. 生成自然语言诊断综述
        StringBuilder summaryBuilder = new StringBuilder();
        summaryBuilder.append(String.format("链路 [%s] 总耗时 %.1fms，包含 %d 个 Span，涉及 %d 个微服务 %s。",
                traceId, totalTraceDurationMs, parsedSpans.size(), serviceSet.size(), serviceSet));

        if (!errorSpans.isEmpty()) {
            ErrorSpanInfo firstError = errorSpans.get(0);
            summaryBuilder.append(String.format(" 【异常定位】发现 %d 个错误 Span！关键报错发生在服务 '%s' 的接口 '%s' (原因: %s)。",
                    errorSpans.size(), firstError.getServiceName(), firstError.getOperationName(),
                    firstError.getErrorMessage() != null ? firstError.getErrorMessage() : (firstError.getErrorType() != null ? firstError.getErrorType() : "status >= 400")));
        } else {
            summaryBuilder.append(" 未发现报错 Span。");
        }

        if (!loopingPatterns.isEmpty()) {
            LoopingCallPattern firstLoop = loopingPatterns.get(0);
            summaryBuilder.append(String.format(" 【微循环瓶颈】检测到潜在 N+1 循环调用：服务 '%s' 执行 '%s' 达 %d 次，累计占用耗时 %.1fms (%.1f%%)。",
                    firstLoop.getServiceName(), firstLoop.getOperationName(), firstLoop.getCount(),
                    firstLoop.getTotalDurationMs(), firstLoop.getPercentageOfTotal()));
        }

        return TraceSummary.builder()
                .traceId(traceId)
                .totalDurationMs(totalTraceDurationMs)
                .spanCount(parsedSpans.size())
                .serviceCount(serviceSet.size())
                .services(new ArrayList<>(serviceSet))
                .loopingPatterns(loopingPatterns)
                .slowSpans(slowSpans)
                .errorSpans(errorSpans)
                .summaryText(summaryBuilder.toString())
                .build();
    }

    private ParsedSpan parseSpan(Map<String, Object> map, Map<String, Object> processes, boolean isJaeger) {
        ParsedSpan s = new ParsedSpan();
        s.spanId = String.valueOf(map.getOrDefault("spanID", map.getOrDefault("spanId", UUID.randomUUID().toString())));
        s.operationName = String.valueOf(map.getOrDefault("operationName", map.getOrDefault("operation", "unknown")));

        // 提取父 Span ID（兼容 Jaeger references 与 parentSpanID）
        s.parentSpanId = extractParentSpanId(map);

        // 提取微服务名称（优先 processes 字典映射，彻底消除 unknown）
        s.serviceName = extractServiceName(map, processes);

        // 提取时间戳与耗时（微秒转毫秒）
        Object stObj = map.getOrDefault("startTime", map.get("start_time"));
        if (stObj instanceof Number) {
            s.startTimeMicros = ((Number) stObj).longValue();
        }

        Object durObj = map.getOrDefault("duration", 0L);
        long rawDur = 0L;
        if (durObj instanceof Number) {
            rawDur = ((Number) durObj).longValue();
        }
        s.durationMicros = rawDur;

        // 耗时毫秒转换：Jaeger 格式或时间戳为微秒级（>10000）则除以 1000.0
        if (isJaeger || rawDur > 10000 || s.startTimeMicros > 1_000_000_000_000_000L) {
            s.durationMs = Math.round((rawDur / 1000.0) * 100.0) / 100.0;
        } else {
            s.durationMs = rawDur;
        }

        // 提取 tags 与错误信息
        extractErrorAndTags(s, map);

        return s;
    }

    private String extractParentSpanId(Map<String, Object> map) {
        if (map.containsKey("parentSpanID")) {
            return String.valueOf(map.get("parentSpanID"));
        }
        if (map.containsKey("parentSpanId")) {
            return String.valueOf(map.get("parentSpanId"));
        }
        if (map.containsKey("parentId")) {
            return String.valueOf(map.get("parentId"));
        }
        Object refsObj = map.get("references");
        if (refsObj instanceof List<?> refs) {
            for (Object r : refs) {
                if (r instanceof Map<?, ?> refMap) {
                    Object refType = refMap.get("refType");
                    String sid = refMap.containsKey("spanID") ? String.valueOf(refMap.get("spanID"))
                            : (refMap.containsKey("spanId") ? String.valueOf(refMap.get("spanId")) : null);
                    if (sid != null && !sid.isEmpty()) {
                        if (refType == null || "CHILD_OF".equalsIgnoreCase(String.valueOf(refType))) {
                            return sid;
                        }
                    }
                }
            }
        }
        return null;
    }

    private String extractServiceName(Map<String, Object> map, Map<String, Object> processes) {
        // 1. span 自身直接包含 serviceName
        if (map.containsKey("serviceName")) {
            String svc = String.valueOf(map.get("serviceName"));
            if (!svc.isEmpty() && !"unknown".equalsIgnoreCase(svc)) {
                return svc;
            }
        }
        // 2. span 自身直接内嵌 process 对象
        if (map.get("process") instanceof Map<?, ?> processMap) {
            Object svc = processMap.get("serviceName");
            if (svc != null && !String.valueOf(svc).isEmpty() && !"unknown".equalsIgnoreCase(String.valueOf(svc))) {
                return String.valueOf(svc);
            }
        }
        // 3. 基于 processID 在 processes 字典中查找（Jaeger UI 核心规范）
        Object procIdObj = map.getOrDefault("processID", map.get("processId"));
        if (procIdObj != null && processes != null) {
            Object procObj = processes.get(String.valueOf(procIdObj));
            if (procObj instanceof Map<?, ?> procMap) {
                Object svc = procMap.get("serviceName");
                if (svc != null && !String.valueOf(svc).isEmpty() && !"unknown".equalsIgnoreCase(String.valueOf(svc))) {
                    return String.valueOf(svc);
                }
            }
        }
        // 4. 回退检查 tags 中的 service.name 或 peer.service
        Object tagsObj = map.get("tags");
        if (tagsObj instanceof List<?> tagList) {
            for (Object item : tagList) {
                if (item instanceof Map<?, ?> tm) {
                    String key = String.valueOf(tm.get("key"));
                    if ("service.name".equalsIgnoreCase(key) || "peer.service".equalsIgnoreCase(key)) {
                        Object val = tm.get("value");
                        if (val != null && !String.valueOf(val).isEmpty()) {
                            return String.valueOf(val);
                        }
                    }
                }
            }
        }
        return "unknown";
    }

    private void extractErrorAndTags(ParsedSpan s, Map<String, Object> map) {
        Object tagsObj = map.get("tags");
        if (tagsObj instanceof List<?> tagList) {
            for (Object item : tagList) {
                if (item instanceof Map<?, ?> tm) {
                    String key = String.valueOf(tm.get("key"));
                    Object val = tm.get("value");
                    checkAndExtractTag(s, key, val);
                }
            }
        } else if (tagsObj instanceof Map<?, ?> tm) {
            for (Map.Entry<?, ?> e : tm.entrySet()) {
                checkAndExtractTag(s, String.valueOf(e.getKey()), e.getValue());
            }
        }

        // 检查 Jaeger logs 获取异常详情与堆栈
        if (s.isError && (s.errorMessage == null || s.errorMessage.isEmpty())) {
            Object logsObj = map.get("logs");
            if (logsObj instanceof List<?> logs) {
                for (Object logEntry : logs) {
                    if (logEntry instanceof Map<?, ?> lm) {
                        Object fieldsObj = lm.get("fields");
                        if (fieldsObj instanceof List<?> fields) {
                            for (Object f : fields) {
                                if (f instanceof Map<?, ?> fm) {
                                    String k = String.valueOf(fm.get("key"));
                                    Object v = fm.get("value");
                                    if ("message".equalsIgnoreCase(k) || "error.message".equalsIgnoreCase(k)
                                            || "stack".equalsIgnoreCase(k) || "error.kind".equalsIgnoreCase(k)) {
                                        if (v != null && !String.valueOf(v).isEmpty()) {
                                            s.errorMessage = String.valueOf(v);
                                            break;
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (s.errorMessage != null && !s.errorMessage.isEmpty()) {
                        break;
                    }
                }
            }
        }
    }

    private void checkAndExtractTag(ParsedSpan s, String key, Object val) {
        s.keyTags.put(key, String.valueOf(val));
        String keyLower = key.toLowerCase(Locale.ROOT);
        if ("error".equals(keyLower)) {
            if (Boolean.TRUE.equals(val) || "true".equalsIgnoreCase(String.valueOf(val))) {
                s.isError = true;
            }
        } else if ("otel.status_code".equals(keyLower)) {
            if ("ERROR".equalsIgnoreCase(String.valueOf(val))) {
                s.isError = true;
                s.errorType = "ERROR";
            }
        } else if ("http.status_code".equals(keyLower) || "status_code".equals(keyLower)) {
            if (val instanceof Number && ((Number) val).intValue() >= 400) {
                s.isError = true;
                s.errorType = "HTTP_" + val;
            }
        } else if ("rpc.status_code".equals(keyLower)) {
            if (val instanceof Number && ((Number) val).intValue() != 0) {
                s.isError = true;
                s.errorType = "RPC_" + val;
            }
        } else if ("message".equals(keyLower) || "error.message".equals(keyLower) || "exception.message".equals(keyLower)) {
            s.errorMessage = String.valueOf(val);
        } else if ("error.type".equals(keyLower) || "exception.type".equals(keyLower)) {
            s.errorType = String.valueOf(val);
        }
    }

    private static long mergeIntervals(List<long[]> intervals) {
        if (intervals == null || intervals.isEmpty()) {
            return 0L;
        }
        intervals.sort(Comparator.comparingLong(a -> a[0]));
        long total = 0;
        long curStart = intervals.get(0)[0];
        long curEnd = intervals.get(0)[1];
        for (int i = 1; i < intervals.size(); i++) {
            long[] next = intervals.get(i);
            if (next[0] <= curEnd) {
                curEnd = Math.max(curEnd, next[1]);
            } else {
                total += (curEnd - curStart);
                curStart = next[0];
                curEnd = next[1];
            }
        }
        total += (curEnd - curStart);
        return total;
    }

    private TraceSummary emptySummary(String traceId, String message) {
        return TraceSummary.builder()
                .traceId(traceId)
                .spanCount(0)
                .serviceCount(0)
                .totalDurationMs(0.0)
                .summaryText(message)
                .loopingPatterns(Collections.emptyList())
                .slowSpans(Collections.emptyList())
                .errorSpans(Collections.emptyList())
                .services(Collections.emptyList())
                .build();
    }

    private static class ParsedSpan {
        String spanId;
        String parentSpanId;
        String operationName;
        String serviceName;
        long startTimeMicros;
        long durationMicros;
        double durationMs;
        double selfTimeMs;
        boolean isError;
        String errorMessage;
        String errorType;
        Map<String, String> keyTags = new HashMap<>();
    }
}
