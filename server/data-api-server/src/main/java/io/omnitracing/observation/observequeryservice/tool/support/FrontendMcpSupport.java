package io.omnitracing.observation.observequeryservice.tool.support;

import io.omnitracing.observation.core.model.log.LogDataResp;
import io.omnitracing.observation.observequeryservice.model.metric.MetricSeries;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;

/**
 * 前端 MCP 工具迁移共用的校验、指标聚合和日志分析逻辑。
 */
public final class FrontendMcpSupport {

    public static final int MAX_QUERY_WINDOW_SECONDS = 31 * 24 * 3600;
    public static final int MIN_STEP_SECONDS = 15;
    public static final int TARGET_POINT_COUNT = 60;

    public static final List<String> LOG_CATEGORIES = List.of(
            "api_error", "resource_error", "js_or_runtime_error", "view", "api", "resource", "other");
    private static final Set<String> ERROR_CATEGORIES = Set.of(
            "api_error", "resource_error", "js_or_runtime_error");
    private static final Set<String> JS_ERROR_SEVERITIES = Set.of(
            "ERROR", "PROMISE_ERROR", "SCRIPT_ERROR", "CUSTOM_ERROR", "BLANK_SCREEN");

    private static final Pattern SAFE_IDENTIFIER = Pattern.compile("^[A-Za-z0-9_.-]{1,128}$");
    private static final Pattern NUMERIC_TEXT = Pattern.compile("^\\d+$");

    private FrontendMcpSupport() {
    }

    public static void ensureRange(Long start, Long end) {
        if (start == null || end == null) {
            throw new IllegalArgumentException("时间参数必须同时提供");
        }
        if (end <= start) {
            throw new IllegalArgumentException("时间范围非法：end 必须大于 start");
        }
    }

    public static int resolveQueryStep(long start, long end, Integer step) {
        long rangeSeconds = end - start;
        if (rangeSeconds > MAX_QUERY_WINDOW_SECONDS) {
            throw new IllegalArgumentException("查询窗口过大：不得超过 " + MAX_QUERY_WINDOW_SECONDS + " 秒");
        }
        if (step != null) {
            if (step <= 0) {
                throw new IllegalArgumentException("step 必须为正数");
            }
            if (step > rangeSeconds) {
                throw new IllegalArgumentException("step 不得大于查询窗口跨度");
            }
            return step;
        }
        long autoStep = (rangeSeconds + TARGET_POINT_COUNT - 1) / TARGET_POINT_COUNT;
        return (int) Math.min(rangeSeconds, Math.max(MIN_STEP_SECONDS, autoStep));
    }

    public static int resolveMetricStep(String computeType, long start, long end, Integer stepOverride) {
        if (stepOverride != null) {
            return resolveQueryStep(start, end, stepOverride);
        }
        if (FrontendMetricRegistry.COMPUTE_INCREASE.equals(computeType)) {
            return (int) (end - start);
        }
        return resolveQueryStep(start, end, null);
    }

    public static String buildScopedLogQuery(String service, String namespace, String queryTail) {
        String prefix = "{service.name=" + service + ", service.namespace=" + namespace + "}";
        String tail = queryTail == null ? "" : queryTail.trim();
        return tail.isEmpty() ? prefix : prefix + " | " + tail;
    }

    public static void requireSafeIdentifier(String name, String value) {
        if (value == null || !SAFE_IDENTIFIER.matcher(value).matches()) {
            throw new IllegalArgumentException(name + " 非法，只允许字母、数字、下划线、点和短横线，长度 1-128");
        }
    }

    public static Map<String, String> parseSeriesLabels(String seriesName) {
        Map<String, String> labels = new LinkedHashMap<>();
        if (seriesName == null || seriesName.isEmpty()) {
            return labels;
        }
        for (String part : seriesName.split(",(?=[A-Za-z0-9_.-]+=)")) {
            int index = part.indexOf('=');
            if (index > 0) {
                labels.put(part.substring(0, index), part.substring(index + 1));
            }
        }
        return labels;
    }

    public static double totalIncrease(List<MetricSeries> seriesList) {
        if (seriesList == null) {
            return 0D;
        }
        double total = 0D;
        for (MetricSeries series : seriesList) {
            for (Double value : points(series)) {
                if (value != null && Double.isFinite(value)) {
                    total += value;
                }
            }
        }
        return total;
    }

    public static Double latestMax(List<MetricSeries> seriesList) {
        if (seriesList == null) {
            return null;
        }
        Long latestTimestamp = null;
        Double latestValue = null;
        for (MetricSeries series : seriesList) {
            if (series == null || series.getTimeStamp() == null || series.getValues() == null) {
                continue;
            }
            int size = Math.min(series.getTimeStamp().size(), series.getValues().size());
            for (int i = 0; i < size; i++) {
                Long timestamp = series.getTimeStamp().get(i);
                Double value = series.getValues().get(i);
                if (timestamp == null || value == null || !Double.isFinite(value)) {
                    continue;
                }
                if (latestTimestamp == null || timestamp > latestTimestamp) {
                    latestTimestamp = timestamp;
                    latestValue = value;
                } else if (timestamp.equals(latestTimestamp)) {
                    latestValue = latestValue == null ? value : Math.max(latestValue, value);
                }
            }
        }
        return latestValue;
    }

    public static List<Map<String, Object>> groupIncreaseTotals(List<MetricSeries> seriesList, String groupKey) {
        Map<String, double[]> buckets = new LinkedHashMap<>();
        Map<String, Integer> seriesCounts = new LinkedHashMap<>();
        if (seriesList != null) {
            for (MetricSeries series : seriesList) {
                Map<String, String> labels = parseSeriesLabels(series == null ? null : series.getSeriesName());
                String group = labels.getOrDefault(groupKey, "<unlabeled>");
                double sum = 0D;
                for (Double value : points(series)) {
                    if (value != null && Double.isFinite(value)) {
                        sum += value;
                    }
                }
                buckets.computeIfAbsent(group, key -> new double[]{0D})[0] += sum;
                seriesCounts.merge(group, 1, Integer::sum);
            }
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map.Entry<String, double[]> entry : buckets.entrySet()) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("group", entry.getKey());
            item.put("total", entry.getValue()[0]);
            item.put("seriesCount", seriesCounts.getOrDefault(entry.getKey(), 0));
            result.add(item);
        }
        result.sort((a, b) -> Double.compare((Double) b.get("total"), (Double) a.get("total")));
        return result;
    }

    public static Double safeRatio(Double numerator, Double denominator) {
        if (numerator == null || denominator == null || denominator == 0D) {
            return null;
        }
        return numerator / denominator;
    }

    public static String classifyLog(Map<String, Object> log) {
        String severity = asString(log.get("severity")).toUpperCase();
        String logType = asString(firstNonNull(log.get("tags.type"), log.get("type"))).toLowerCase();
        String level = asString(log.get("tags.level")).toLowerCase();
        String status = asString(log.get("tags.status"));
        boolean isErr = "true".equalsIgnoreCase(asString(log.get("tags.isErr")));

        boolean httpError = "api".equals(logType)
                && ("ERROR".equals(severity) || isErr || status.startsWith("4") || status.startsWith("5"));
        if (severity.contains("AJAX") || httpError) {
            return "api_error";
        }
        boolean resourceError = "assets_speed".equals(logType)
                && ("ERROR".equals(severity) || status.startsWith("4") || status.startsWith("5"));
        if (resourceError) {
            return "resource_error";
        }
        if (JS_ERROR_SEVERITIES.contains(severity) || "error".equals(level) || "js_error".equals(level)) {
            return "js_or_runtime_error";
        }
        if (Set.of("pv", "view", "page", "page_view").contains(logType)) {
            return "view";
        }
        if ("api".equals(logType)) {
            return "api";
        }
        if ("assets_speed".equals(logType)) {
            return "resource";
        }
        return "other";
    }

    public static long logTime(Map<String, Object> log) {
        for (String key : List.of("_time", "time", "timestamp", "start_time")) {
            Object value = log.get(key);
            Long parsed = parseTimestamp(value);
            if (parsed != null) {
                return parsed;
            }
        }
        return 0L;
    }

    public static Map<String, Object> toEvidence(Map<String, Object> log) {
        Map<String, Object> evidence = new LinkedHashMap<>();
        evidence.put("time", firstNonNull(log.get("_time"), log.get("time"), log.get("timestamp")));
        evidence.put("category", classifyLog(log));
        evidence.put("severity", log.get("severity"));
        evidence.put("type", log.get("tags.type"));
        evidence.put("url", firstNonNull(log.get("tags.url"), log.get("url")));
        evidence.put("status", log.get("tags.status"));
        evidence.put("message", firstNonNull(log.get("_msg"), log.get("message")));
        return evidence;
    }

    public static Map<String, Object> summarizeLogs(List<Map<String, Object>> logs) {
        Map<String, Object> counts = new LinkedHashMap<>();
        Map<String, List<Map<String, Object>>> examples = new LinkedHashMap<>();
        for (String category : LOG_CATEGORIES) {
            counts.put(category, 0);
            examples.put(category, new ArrayList<>());
        }
        for (Map<String, Object> log : logs) {
            String category = classifyLog(log);
            counts.merge(category, 1, (a, b) -> (Integer) a + (Integer) b);
            List<Map<String, Object>> categoryExamples = examples.get(category);
            if (categoryExamples != null && categoryExamples.size() < 5) {
                categoryExamples.add(toEvidence(log));
            }
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("total", logs.size());
        result.put("counts", counts);
        result.put("examples", examples);
        return result;
    }

    public static Map<String, Object> collectSignals(List<Map<String, Object>> logs) {
        List<Map<String, Object>> sorted = new ArrayList<>(logs);
        sorted.sort(Comparator.comparingLong(FrontendMcpSupport::logTime));

        Map<String, Integer> errorCounts = new LinkedHashMap<>();
        Map<String, ApiBucket> apiBuckets = new LinkedHashMap<>();
        String firstErrorCategory = null;
        Object firstErrorTime = null;
        int errorsTotal = 0;

        for (Map<String, Object> log : sorted) {
            String category = classifyLog(log);
            if (!ERROR_CATEGORIES.contains(category)) {
                continue;
            }
            errorsTotal++;
            errorCounts.merge(category, 1, Integer::sum);
            if (firstErrorCategory == null) {
                firstErrorCategory = category;
                firstErrorTime = firstNonNull(log.get("_time"), log.get("time"), log.get("timestamp"));
            }
            String url = asString(firstNonNull(log.get("tags.url"), log.get("url"))).trim();
            if (url.isEmpty()) {
                continue;
            }
            ApiBucket bucket = apiBuckets.computeIfAbsent(url, key -> new ApiBucket(key));
            bucket.count++;
            String status = asString(log.get("tags.status"));
            if (!status.isEmpty()) {
                bucket.statuses.add(status);
            }
        }

        List<Map<String, Object>> suspectApis = new ArrayList<>();
        for (ApiBucket bucket : apiBuckets.values()) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("url", bucket.url);
            item.put("count", bucket.count);
            item.put("statuses", new ArrayList<>(bucket.statuses));
            suspectApis.add(item);
        }
        suspectApis.sort((a, b) -> Integer.compare((Integer) b.get("count"), (Integer) a.get("count")));
        if (suspectApis.size() > 5) {
            suspectApis = new ArrayList<>(suspectApis.subList(0, 5));
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("firstErrorCategory", firstErrorCategory);
        result.put("firstErrorTime", firstErrorTime);
        result.put("errorCounts", errorCounts);
        result.put("errorsTotal", errorsTotal);
        result.put("suspectApis", suspectApis);
        return result;
    }

    public static Map<String, Object> flattenLog(LogDataResp response) {
        Map<String, Object> flat = new LinkedHashMap<>();
        if (response.getLog() != null) {
            flat.putAll(response.getLog());
        }
        flat.put("idx", response.getIdx());
        return flat;
    }

    private static Long parseTimestamp(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return normalizeTimestamp(number.doubleValue());
        }
        String text = String.valueOf(value).trim();
        if (text.isEmpty()) {
            return null;
        }
        if (NUMERIC_TEXT.matcher(text).matches()) {
            try {
                return normalizeTimestamp(Double.parseDouble(text));
            } catch (NumberFormatException e) {
                return null;
            }
        }
        try {
            return Instant.parse(text).toEpochMilli();
        } catch (Exception ignored) {
            try {
                return OffsetDateTime.parse(text).toInstant().toEpochMilli();
            } catch (Exception ignoredAgain) {
                return null;
            }
        }
    }

    private static long normalizeTimestamp(double value) {
        if (!Double.isFinite(value)) {
            return 0L;
        }
        return value < 1_000_000_000_000D ? (long) (value * 1000D) : (long) value;
    }

    private static List<Double> points(MetricSeries series) {
        if (series == null || series.getValues() == null) {
            return List.of();
        }
        return series.getValues();
    }

    private static Object firstNonNull(Object... values) {
        for (Object value : values) {
            if (value != null) {
                return value;
            }
        }
        return null;
    }

    private static String asString(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static final class ApiBucket {
        private final String url;
        private int count;
        private final Set<String> statuses = new TreeSet<>();

        private ApiBucket(String url) {
            this.url = url;
        }
    }
}
