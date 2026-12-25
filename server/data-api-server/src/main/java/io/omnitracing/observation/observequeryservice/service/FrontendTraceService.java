package io.omnitracing.observation.observequeryservice.service;

import io.omnitracing.observation.core.model.log.LogDataResp;
import io.omnitracing.observation.core.model.trace.TraceDetail;
import io.omnitracing.observation.observequeryservice.exception.ServiceException;
import io.omnitracing.observation.observequeryservice.model.log.LogFieldValuesData;
import io.omnitracing.observation.observequeryservice.model.log.LogFieldValuesRequest;
import io.omnitracing.observation.observequeryservice.model.log.LogQueryRequest;
import io.omnitracing.observation.observequeryservice.model.metric.ObserveBaseResponse;
import io.omnitracing.observation.observequeryservice.tool.support.FrontendTraceConverter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 前端 session trace：通过日志查询还原 session/view/action 调用链。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FrontendTraceService {

    private static final String DEFAULT_NAMESPACE = "prod";
    private static final int DEFAULT_TIME_RANGE_SECONDS = 1800 * 6;
    private static final long SECONDS_TO_MILLIS_BOUNDARY = 100_000_000_000L;
    private static final int LOG_LIMIT = 1000;
    private static final int UV_FIELD_VALUE_LIMIT = 10000;

    private final LogService logService;
    private final FrontendTraceConverter frontendTraceConverter;

    public TraceDetail getTraceData(String namespace, String serviceName, String traceId,
                                    Long startTime, Long endTime) {
        if (traceId == null || traceId.isEmpty()) {
            throw new IllegalArgumentException("trace_id 不能为空");
        }
        String resolvedNamespace = namespace == null || namespace.isEmpty() ? DEFAULT_NAMESPACE : namespace;
        long[] timeRange = resolveTimeRange(startTime, endTime);
        String query = buildBaseQuery(resolvedNamespace, serviceName)
                + " | tags.session.id:=\"" + traceId + "\" | not scope.name:=\"pv\"";

        log.info("查询前端trace日志: namespace={}, serviceName={}, traceId={}, start={}, end={}, query={}",
                resolvedNamespace, serviceName, traceId, timeRange[0], timeRange[1], query);

        LogQueryRequest request = LogQueryRequest.builder()
                .query(query)
                .start(timeRange[0])
                .end(timeRange[1])
                .limit(LOG_LIMIT)
                .offset(null)
                .sortType(null)
                .build();

        List<LogDataResp> logData;
        try {
            logData = logService.queryLogs(request);
        } catch (Exception e) {
            log.error("查询前端trace日志失败: traceId={}", traceId, e);
            throw new ServiceException(500, "查询前端trace日志失败: " + e.getMessage());
        }
        return frontendTraceConverter.convert(logData, traceId);
    }

    public long getUvStats(String namespace, String serviceName, Long startTime, Long endTime) {
        String resolvedNamespace = namespace == null || namespace.isEmpty() ? DEFAULT_NAMESPACE : namespace;
        long[] timeRange = resolveTimeRange(startTime, endTime);
        String query = buildBaseQuery(resolvedNamespace, serviceName) + " | tags.type:=\"pv\"";

        log.info("查询前端UV统计: namespace={}, serviceName={}, start={}, end={}, query={}",
                resolvedNamespace, serviceName, timeRange[0], timeRange[1], query);

        LogFieldValuesRequest request = LogFieldValuesRequest.builder()
                .query(query)
                .field("tags.aid")
                .limit(UV_FIELD_VALUE_LIMIT)
                .start(timeRange[0])
                .end(timeRange[1])
                .build();

        ObserveBaseResponse<LogFieldValuesData> response;
        try {
            response = logService.queryLogFieldValues(request);
        } catch (Exception e) {
            log.error("查询前端UV统计失败: namespace={}, serviceName={}", resolvedNamespace, serviceName, e);
            throw new ServiceException(500, "查询前端UV统计失败: " + e.getMessage());
        }
        if (response == null || !response.isOk() || Boolean.FALSE.equals(response.getSuccess())) {
            log.error("查询前端UV统计失败: 下游返回异常, response={}", response);
            String message = response == null ? "observe-data-server 返回为空" : response.getMessage();
            throw new ServiceException(500, "查询前端UV统计失败: " + message);
        }
        LogFieldValuesData data = response.getData();
        if (data == null || data.getValues() == null) {
            return 0L;
        }
        return data.getValues().size();
    }

    private String buildBaseQuery(String namespace, String serviceName) {
        StringBuilder query = new StringBuilder("{service.namespace=\"")
                .append(namespace)
                .append('"');
        if (serviceName != null && !serviceName.isEmpty()) {
            query.append(",service.name=\"").append(serviceName).append('"');
        }
        return query.append('}').toString();
    }

    private long[] resolveTimeRange(Long startTime, Long endTime) {
        long nowSeconds = System.currentTimeMillis() / 1000L;
        long startMillis = startTime == null || startTime <= 0
                ? (nowSeconds - DEFAULT_TIME_RANGE_SECONDS) * 1000L
                : normalizeToMillis(startTime);
        long endMillis = endTime == null || endTime <= 0
                ? nowSeconds * 1000L
                : normalizeToMillis(endTime);
        return new long[]{startMillis, endMillis};
    }

    private long normalizeToMillis(long timestamp) {
        return timestamp < SECONDS_TO_MILLIS_BOUNDARY ? timestamp * 1000L : timestamp;
    }
}
