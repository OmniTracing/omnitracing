package io.omnitracing.observation.core.service;


import org.springframework.util.StringUtils;
import com.fasterxml.jackson.core.type.TypeReference;
import com.google.common.collect.Sets;
import io.omnitracing.observation.core.common.base.BusinessException;
import io.omnitracing.observation.core.storage.log.LogStorage;
import io.omnitracing.observation.core.storage.log.model.Facet;
import io.omnitracing.observation.core.storage.log.model.FieldValueHits;
import io.omnitracing.observation.core.storage.log.model.HitStat;
import io.omnitracing.observation.core.storage.log.model.LogStats;
import io.omnitracing.observation.core.storage.log.model.ValueHits;
import io.omnitracing.observation.core.storage.trace.SampledTraceIdBloomStorage;
import io.omnitracing.observation.core.utils.DataUtils;
import io.omnitracing.observation.core.utils.JsonUtils;
import io.omnitracing.observation.core.web.request.LogFieldValuesRequest;
import io.omnitracing.observation.core.web.request.LogQueryBaseRequest;
import io.omnitracing.observation.core.web.request.LogQueryHitsRequest;
import io.omnitracing.observation.core.web.request.LogQueryRequest;
import io.omnitracing.observation.core.web.response.LogDataResp;
import io.omnitracing.observation.core.web.response.LogHitsStatResponse;
import org.apache.logging.log4j.util.Strings;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static com.google.common.base.Preconditions.checkArgument;
import static io.omnitracing.observation.core.common.enums.ErrorCode.CLIENT_ERROR;
import static io.omnitracing.observation.core.common.enums.ErrorCode.SERVER_INTERNAL_ERROR;

/**
 *
 * Performance tips
 * It is highly recommended to specify a time filter in order to narrow down the search to a specific time range.
 * It is highly recommended to specify a stream filter in order to narrow down the search to specific log streams .
 * It is recommended to specify the log fields you need in query results with the fields pipe , if the selected log entries contain a large number of fields that aren’t interesting to you. This saves disk read IO and CPU time needed for reading and unpacking all the log fields from disk.
 * Move faster filters such as word filter and phrase filter to the beginning of the query. This rule doesn’t apply to time filter and stream filter , which can be put at any place of the query.
 * Move more specific filters, which match lower number of log entries, to the beginning of the query. This rule doesn’t apply to time filter and stream filter , which can be put at any place of the query.
 * If the selected logs are passed to pipes for further transformations and statistics calculations, then it is recommended reducing the number of selected logs by using more specific filters , which return lower number of logs to process by pipes .
 * If the logs are stored at high-latency storage systems such as NFS or S3, then increasing the number of parallel readers can help improve query performance. See these docs for details.
 *
 * 优化项 TODO
 * - [x] 查询范围限制, 目前VlSelect 不太稳定， 容易打爆内存 Crash， 在上层进行保护
 * - [ ] 限制字段查询范围, 但从统一日志定位出发, 对于非 OTEL 日志格式的内容, 无法控制字段范围
 */
// TODO 胶水层, 解析输入参数, 转换为 LogStorage.query(),  进行查询范围控制
@Service
public class LogSearchService {

    private static final Logger logger = LoggerFactory.getLogger(LogSearchService.class);

    private static final Pattern       UTC_TIME_PATTERN = Pattern.compile("\"_time\"\\s*:\\s*\"([^\"]+)\"");

    private static final int           DEFAULT_TAIL_OFFSET_SECONDS = 0;

    private static final int           DEFAULT_TAIL_REFRESH_INTERVAL_MS = 200;

    private final String        LOG_TRACE_ID = "trace_id";
    private final String        LGO_TRACE_TIME = "_time";

    private static final String        LOG_TRACE_SAMPLED_TAG = "trace.sampled";
    private static final Set<String>   LOG_FIELD_NAME_BLACKLIST = Sets.newHashSet(
            "_stream", "code.lineno", "exception.type", "eagleeye.version", "scope.version", LOG_TRACE_SAMPLED_TAG
//            "mtke.cluster_name", "mtke.container_name", "mtke.namespace", "mtke.node_ip", "mtke.pod_name", "mtke.region", "mtke.tke_cluster_id",
//            "code.filepath", "code.function", "code.lineno", "code.namespace"
    );

    private static final Set<String>   LOG_FIELD_NAME_WHITELIST = Sets.newHashSet(
            "_stream_id", "_msg", "_time", "service.name", "service.instance.id", "service.namespace", "service.region", "severity", "trace_id", "span_id"
    );

    private final LogStorage    logStorage;

    @Autowired
    private SampledTraceIdBloomStorage traceStorage;

    public LogSearchService(LogStorage logStorage) {
        this.logStorage = logStorage;
    }

    private void enrichTraceSampledTag(Map<String, Object> jsonLog) {
        String traceId = (String) jsonLog.get(LOG_TRACE_ID);
        String time = (String) jsonLog.get(LGO_TRACE_TIME);
        if (Strings.isEmpty(traceId) || Strings.isEmpty(time)) {
            jsonLog.put(LOG_TRACE_SAMPLED_TAG, false);
            return;
        }
        long ts = Long.parseLong(time);
        if (traceStorage.isBloomFilterReady(ts)) {
            jsonLog.put(LOG_TRACE_SAMPLED_TAG, traceStorage.checkTraceIdSample(traceId, ts));
            return;
        }
        Object existing = jsonLog.get(LOG_TRACE_SAMPLED_TAG);
        boolean sampled = Boolean.TRUE.equals(existing) || "true".equalsIgnoreCase(String.valueOf(existing));
        jsonLog.put(LOG_TRACE_SAMPLED_TAG, sampled);
    }

    public Flux<LogDataResp> queryLogs(LogQueryRequest request) {
        try {
            checkArgument(request.getLimit() > 0 && request.getLimit() <= 1000, "limit must be greater than 0, less than 1k");
            checkArgument(request.getOffset() >= 0, "offset must be greater than or equal to 0");

            int limit = request.getLimit();
            int offset = request.getOffset();

            Long start = request.getStart();
            if (start == null || start <= 0) {
                start = Instant.now().minusSeconds(60 * 60).toEpochMilli(); // default last 1 hour
            }
            String startUTC = convertTimestampToUTC(start);

            Long end = request.getEnd();
            if (end == null || end <= 0) {
                end = Instant.now().toEpochMilli(); // default now
            }
            String endUTC = convertTimestampToUTC(end);

            final String query = buildQuery(request, true, request.getSortType());
            if (logger.isDebugEnabled()) {
                logger.debug("Search Log by query = '{}'", query);
            }
            return logStorage.hitsStats(buildQuery(request), "1d", startUTC, endUTC)
                    .map(stat -> {
                        if (stat == null || CollectionUtils.isEmpty(stat.getHits())) {
                            return 0L;
                        } else {
                            return stat.getHits().get(0).getTotal();
                        }
                    })
                    .onErrorReturn(0L)
                    .defaultIfEmpty(0L)
                    .flatMapMany(
                    total -> logStorage.doQuery(query, limit, offset, startUTC, endUTC)
                            .map(this::convertTimeInJsonString)
                            .index()
                            .map(tuple -> {
                                LogDataResp log = new LogDataResp();
                                Map<String, Object> jsonLog = JsonUtils.toObject(
                                        tuple.getT2(), new TypeReference<Map<String, Object>>() {
                                        });
                                if (jsonLog != null) {
                                    enrichTraceSampledTag(jsonLog);
                                    log.setLog(jsonLog);
                                }
                                long index = tuple.getT1();
                                log.setIdx(offset + index);
                                log.setHasMore(offset + index + 1 < total);
                                return log;
                            }));
                            // TODO resume
        } catch (IllegalArgumentException e) {
            return Flux.error(new BusinessException(
                    CLIENT_ERROR.getCode(), CLIENT_ERROR.getMessage() + e.getMessage()));
        } catch (Throwable e) {
            return Flux.error(new BusinessException(
                    SERVER_INTERNAL_ERROR.getCode(), SERVER_INTERNAL_ERROR.getMessage()));
        }
    }

    /**
     *
     *  It cannot contain the following pipes :
     *  - pipes, which calculate stats over the logs - stats , uniq , top
     *  - pipes, which change the order of logs - sort
     *  - pipes, which limit or ignore some logs - limit , offset .
     *  It must select _time field.
     *  It is recommended to return _stream_id field for more accurate live tailing across multiple streams.
     */
    public Flux<LogDataResp> liveTail(LogQueryRequest request) {
        try {
            // TODO limit, offset, sort, top, uniq, stats pipe is not allowed
            String query = buildQuery(request);
            if (logger.isDebugEnabled()) {
                logger.debug("Tail Log by query = '{}'", query);
            }

	        int offset = request.getOffset() > 0 ? request.getOffset() : DEFAULT_TAIL_OFFSET_SECONDS;
	        if (request.getStart() != null) {
		        long currentTimeMillis = Instant.now().toEpochMilli();
		        long startTimeMillis = request.getStart();
		        int baseOffset = (int) ((currentTimeMillis - startTimeMillis) / 1000);

		        if (request.getOffset() > 0) {
			        offset = baseOffset + request.getOffset();
		        } else {
			        offset = baseOffset;
		        }
	        }
            return logStorage.tail(query, offset, DEFAULT_TAIL_REFRESH_INTERVAL_MS)
                    .map(this::convertTimeInJsonString)
                    .index()
                    .map(tuple -> {
                        LogDataResp log = new LogDataResp();
                        Map<String, Object> jsonLog = JsonUtils.toObject(
                                tuple.getT2(), new TypeReference<Map<String, Object>>() {
                                });
                        if (jsonLog != null) {
                            jsonLog.put(LOG_TRACE_SAMPLED_TAG, false);
                            log.setLog(jsonLog);
                        }
                        long index = tuple.getT1();
                        log.setIdx(index);
                        log.setHasMore(true);
                        return log;
                    });
        } catch (IllegalArgumentException e) {
            return Flux.error(new BusinessException(
                    CLIENT_ERROR.getCode(), CLIENT_ERROR.getMessage() + e.getMessage()));
        } catch (Throwable t) {
            return Flux.error(new BusinessException(
                    SERVER_INTERNAL_ERROR.getCode(), SERVER_INTERNAL_ERROR.getMessage()));
        }
    }

    public Mono<LogHitsStatResponse> hitsStats(LogQueryHitsRequest request) {
        try {
            checkArgument(request.getStep() > 0, "step must be greater than 0 seconds");

            Long start = request.getStart();
            if (start == null || start <= 0) {
                start = Instant.now().minusSeconds(60 * 60).toEpochMilli(); // default last 1 hour
            }
            String startUTC = convertTimestampToUTC(start);

            Long end = request.getEnd();
            if (end == null || end <= 0) {
                end = Instant.now().toEpochMilli(); // default now
            }
            String endUTC = convertTimestampToUTC(end);

            String step = DataUtils.calcStep(request.getStep(), 300, start / 1000, end / 1000) + "s";
            String field = request.getField();

            String query = buildQuery(request, false, 0);
            if (logger.isDebugEnabled()) {
                logger.debug("Query hits by query={}", query);
            }

            return logStorage.hitsStatsByField(query, field, step, startUTC, endUTC)
                    .map(this::convertToLogHitsStatResponse)
                    .doOnError(error -> logger.error("Error converting hit stats: {}", error.getMessage()));

        } catch (IllegalArgumentException e) {
            return Mono.error(new BusinessException(
                    CLIENT_ERROR.getCode(), CLIENT_ERROR.getMessage() + e.getMessage()));
        } catch (Throwable t) {
            return Mono.error(new BusinessException(
                    SERVER_INTERNAL_ERROR.getCode(), SERVER_INTERNAL_ERROR.getMessage()));
        }
    }

    private LogHitsStatResponse convertToLogHitsStatResponse(HitStat hitStat) {
        if (hitStat == null) {
            return new LogHitsStatResponse(new ArrayList<>());
        }
        List<LogHitsStatResponse.Entry> entries = hitStat.getHits() != null
                ? hitStat.getHits().stream()
                        .filter(Objects::nonNull)
                        .map(this::convertHitToEntry)
                        .collect(Collectors.toList())
                : new ArrayList<>();

        return new LogHitsStatResponse(entries);
    }

    private LogHitsStatResponse.Entry convertHitToEntry(HitStat.Entry hit) {
        LogHitsStatResponse.Entry entry = new LogHitsStatResponse.Entry();
        entry.setFields(hit.getFields());
        entry.setTotal(hit.getTotal());

        if (hit.getTimestamps() != null) {
            for (int i = 0; i < hit.getTimestamps().length; i++) {
                entry.getTimestamps().add(convertUTCToTimestamp(hit.getTimestamps()[i]));
                entry.getValues().add(hit.getValues()[i]);
            }
        }
        return entry;
    }

    public Mono<FieldValueHits> fieldNames(LogQueryBaseRequest request) {
        try {
            String query = request.getQuery();

            Long start = request.getStart();
            if (start == null || start <= 0) {
                start = Instant.now().minusSeconds(60 * 60).toEpochMilli(); // default last 1 hour
            }
            String startUTC = convertTimestampToUTC(start);

            Long end = request.getEnd();
            if (end == null || end <= 0) {
                end = Instant.now().toEpochMilli(); // default now
            }
            String endUTC = convertTimestampToUTC(end);

            return logStorage.fieldNames(query, startUTC, endUTC)
                    .map(result -> {
                        if (result == null || CollectionUtils.isEmpty(result.getValues())) {
                            return result; // 直接返回原结果而不是false
                        }
                        List<ValueHits> filteredFieldNames = result.getValues().stream()
//                                .filter(fieldName -> LOG_FIELD_NAME_WHITELIST.contains(fieldName.getValue()))
                                .filter(fieldName -> !LOG_FIELD_NAME_BLACKLIST.contains(fieldName.getValue()))
                                .collect(Collectors.toList());
                        result.setValues(filteredFieldNames);
                        return result;
                    });

        } catch (IllegalArgumentException e) {
            return Mono.error(new BusinessException(
                    CLIENT_ERROR.getCode(), CLIENT_ERROR.getMessage() + e.getMessage()));
        } catch (Throwable t) {
            return Mono.error(new BusinessException(
                    SERVER_INTERNAL_ERROR.getCode(), SERVER_INTERNAL_ERROR.getMessage()));
        }
    }

    public Mono<FieldValueHits> fieldValues(LogFieldValuesRequest request) {
        try {
            checkArgument(request.getField() != null, "field should not be null");
            checkArgument(request.getLimit() > 0, "limit must be greater than 0");

            Long start = request.getStart();
            if (start == null || start <= 0) {
                start = Instant.now().minusSeconds(60 * 60).toEpochMilli(); // default last 1 hour
            }
            String startUTC = convertTimestampToUTC(start);

            Long end = request.getEnd();
            if (end == null || end <= 0) {
                end = Instant.now().toEpochMilli(); // default now
            }
            String endUTC = convertTimestampToUTC(end);

            int limit = request.getLimit();
            String field = request.getField();
            String query = request.getQuery();

            if (logger.isDebugEnabled()) {
                logger.debug("Query filed_values by query={}", query);
            }
            return logStorage.fieldValues(query, field, limit, startUTC, endUTC)
                    .doOnSuccess(result -> logger.info("query field values result: {}", result))
                    .doOnError(error -> logger.error("Error querying field-values: {}", error.getMessage()));
        } catch (IllegalArgumentException e) {
            return Mono.error(new BusinessException(
                    CLIENT_ERROR.getCode(), CLIENT_ERROR.getMessage() + e.getMessage()));
        } catch (Throwable t) {
            return Mono.error(new BusinessException(
                    SERVER_INTERNAL_ERROR.getCode(), SERVER_INTERNAL_ERROR.getMessage()));
        }
    }

    // 暂时没用
    public Mono<FieldValueHits> streamIds(LogQueryRequest request) {
        String query = buildQuery(request);
        return logStorage.streamIds(query);
    }

    public Mono<FieldValueHits> streams(LogQueryRequest request) {
        if (!hasNeceConditions(request.getQuery())) {
            throw new BusinessException(
                    CLIENT_ERROR.getCode(), CLIENT_ERROR.getMessage() + " Missing required service.name and service.namespace filters");
        }

        try {
            Long start = request.getStart();
            if (start == null || start <= 0) {
                start = Instant.now().minusSeconds(60 * 60).toEpochMilli(); // default last 1 hour
            }
            String startUTC = convertTimestampToUTC(start);

            Long end = request.getEnd();
            if (end == null || end <= 0) {
                end = Instant.now().toEpochMilli(); // default now
            }
            String endUTC = convertTimestampToUTC(end);

            return logStorage.streams(request.getQuery(), startUTC, endUTC)
                    .doOnSuccess(result -> logger.info("Log Streams result: {}", result))
                    .doOnError(error -> logger.error("Error querying log-streams: {}", error.getMessage()));
        } catch (IllegalArgumentException e) {
            return Mono.error(new BusinessException(
                    CLIENT_ERROR.getCode(), CLIENT_ERROR.getMessage() + e.getMessage()));
        } catch (Throwable t) {
            return Mono.error(new BusinessException(
                    SERVER_INTERNAL_ERROR.getCode(), SERVER_INTERNAL_ERROR.getMessage()));
        }
    }

    public Mono<LogStats> statsVectorQuery(final String ql) {
        // 必要条件校验, 避免扫描范围过大
        if (ql == null || !ql.startsWith("_time")) {
            throw new BusinessException(
                    CLIENT_ERROR.getCode(), CLIENT_ERROR.getMessage() + " Missing required _time filter");
        }
        if (!hasNeceConditions(ql)) {
            throw new BusinessException(
                    CLIENT_ERROR.getCode(), CLIENT_ERROR.getMessage() + " Missing required service.name and service.namespace filters");
        }
        return logStorage.statsVector(ql);
    }

    public Mono<LogStats> statsRangeQuery(final String ql) {
        // 必要条件校验, 避免扫描范围过大
        if (ql == null || !ql.startsWith("_time")) {
            throw new BusinessException(
                    CLIENT_ERROR.getCode(), CLIENT_ERROR.getMessage() + " Missing required _time filter");
        }
        if (!hasNeceConditions(ql)) {
            throw new BusinessException(
                    CLIENT_ERROR.getCode(), CLIENT_ERROR.getMessage() + " Missing required service.name and service.namespace filters");
        }
        return logStorage.statsRange(ql);
    }

    private boolean hasNeceConditions(String query) {
        Pattern serviceNamePattern = Pattern.compile("service\\.name\\s*:");
        Pattern serviceNamespacePattern = Pattern.compile("service\\.namespace\\s*:");

        boolean hasServiceName = serviceNamePattern.matcher(query).find();
        boolean hasServiceNamespace = serviceNamespacePattern.matcher(query).find();

        return hasServiceName && hasServiceNamespace;
    }

    // 暂时没用
    public Mono<Facet> facets(LogQueryRequest request) {
        String query = buildQuery(request);
        return logStorage.facets(query);
    }

    // TODO 替换为语法构造器
    public String buildQuery(LogQueryBaseRequest request) {
        return buildQuery(request, false, 0);
    }
    public String buildQuery(LogQueryBaseRequest request, boolean sortable, int sortType) {
        String rawQuery = (request == null || !StringUtils.hasText(request.getQuery())) ? "*" : request.getQuery();

        List<String> parts = new ArrayList<>();
        parts.add(rawQuery);

        // TODO 面向 Query 语句进行合法性校验 ??

        if (sortable) {
            parts.add("| sort by (_time) " + (sortType == 1 ? "desc" : "asc"));
        }

        return String.join(" ", parts);
    }

    public static boolean validate(LogQueryRequest request) {
        return true;
    }

    private String convertTimeInJsonString(String jsonLog) {
        try {
            Matcher matcher = UTC_TIME_PATTERN.matcher(jsonLog);
            if (matcher.find()) {
                String utcTime = matcher.group(1);
                return jsonLog.replace(utcTime, "" + convertUTCToTimestamp(utcTime));
            }
        } catch (Exception e) {
            logger.warn("Failed to convert time in JSON string", e);
            return jsonLog;
        }
        return jsonLog;
    }

    public long convertUTCToTimestamp(String utcTimeString) {
        try {
            Instant instant = Instant.parse(utcTimeString);
            return instant.toEpochMilli();
        } catch (Exception e) {
            logger.warn("Failed to parse UTC time string: {}", utcTimeString, e);
            return 0L;
        }
    }

    public String convertTimestampToUTC(long timestamp) {
        Instant instant = Instant.ofEpochMilli(timestamp);
        DateTimeFormatter formatter;
        try {
            formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'").withZone(ZoneOffset.UTC);
        } catch (Exception e) {
            throw new IllegalArgumentException(e);
        }
        return formatter.format(instant);
    }

}
