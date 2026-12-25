package io.omnitracing.observation.core.storage.log;

import io.omnitracing.observation.core.storage.log.model.Facet;
import io.omnitracing.observation.core.storage.log.model.FieldValueHits;
import io.omnitracing.observation.core.storage.log.model.HitStat;
import io.omnitracing.observation.core.storage.log.model.LogStats;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface LogStorage {

    /**
     * Hits Statistics
     *
     * curl http://localhost:9428/select/logsql/hits -d 'query=error' -d 'start=3h' -d 'step=1h'
     * Response:
     * {
     *   "hits": [
     *     {
     *       "fields": {},
     *       "timestamps": [
     *         "2024-01-01T00:00:00Z",
     *         "2024-01-01T01:00:00Z",
     *         "2024-01-01T02:00:00Z"
     *       ],
     *       "values": [
     *         410339,
     *         450311,
     *         899506
     *       ],
     *       "total": 1760176
     *     }
     *   ]
     * }
     *
     */
    default Mono<HitStat> hitsStats(String ql, String step, String start, String end) {
        return this.hitsStatsByField(ql, null, step, start, end);
    }

    Mono<HitStat> hitsStatsByField(String ql, String groupField, String step, String start, String end);

    /**
     * Querying Log Messages
     */
    Flux<String> doQuery(String ql, int limit, int offset, String start, String end);


    /**
     * Tailing Log Streaming
     *
     * curl -N --location 'http://victoria-logs:9428/select/logsql/tail' \
     * --header 'Content-Type: application/x-www-form-urlencoded' \
     * --data-urlencode 'query=*' \
     * --data-urlencode 'offset=30s'
     * --data-urlencode 'refresh_interval=100ms'
     *
     * Response:
     * {"_time":"2025-12-08T07:49:51.57Z","_stream_id":"000000000000000060b90a70bc73d6ce2ce6aa7a562e45ab","_stream":"{agent.version=\"1.0.0\",service.instance.id=\"10.0.0.10\",service.name=\"order-service\",service.namespace=\"prod\"}","_msg":"sample error log","agent.version":"1.0.0","service.instance.id":"10.0.0.10","service.name":"order-service","service.namespace":"prod","severity":"INFO","span_id":"ae8cca2736138e52","trace_id":"7b76a6102f5244298b8a4f4eca8d3f56"}
     */
    Flux<String> tail(String ql, int start_offset_seconds, int refresh_interval_seconds);


    /**
     * Query Facets
     *
     * curl http://localhost:9428/select/logsql/facets -d 'query=_time:1h error'
     * {
     *   "facets": [
     *     {
     *       "field_name": "kubernetes_container_name",
     *       "values": [
     *         {
     *           "field_value": "victoria-logs",
     *           "hits": 442378
     *         },
     *         {
     *           "field_value": "victoria-metrics",
     *           "hits": 34783
     *         }
     *       ]
     *     },
     *     {
     *       "field_name": "kubernetes_pod_name",
     *       "values": [
     *         {
     *           "field_value": "victoria-logs-0",
     *           "hits": 232385
     *         }
     *         {
     *           "field_value": "victoria-logs-1",
     *           "hits": 123898
     *         }
     *       ]
     *     }
     *   ]
     * }
     *
     */
    Mono<Facet> facets(String ql);

    Mono<FieldValueHits> streamIds(String ql);

    Mono<FieldValueHits> streams(String ql, String start, String end);

    /**
     * Querying log field names
     *
     * curl --location 'http://victoria-logs:9428/select/logsql/field_names' \
     * --header 'Content-Type: application/x-www-form-urlencoded' \
     * --data-urlencode 'query=*' \
     * --data-urlencode 'start=24h' \
     * --data-urlencode 'extra_filters={"service.name":"order-service","service.namespace":"prod"}'
     */
    Mono<FieldValueHits> fieldNames(String ql, String start, String end);

    /**
     * Querying log field values
     *
     * curl --location 'http://victoria-logs:9428/select/logsql/field_values' \
     * --header 'Content-Type: application/x-www-form-urlencoded' \
     * --data-urlencode 'query=_time:5m' \
     * --data-urlencode 'field=service.name' \
     * --data-urlencode 'start=30m'
     *
     * {
     *     "values": [
     *         {
     *             "value": "order-service",
     *             "hits": 2325
     *         },
     *         {
     *             "value": "gateway-service",
     *             "hits": 979
     *         }
     *     ]
     * }
     */
    Mono<FieldValueHits> fieldValues(String ql, String field, int limit, String start, String end);


    /**
     * For Log Alert
     *
     * curl http://localhost:9428/select/logsql/stats_query -d 'query=_time:1d | stats by (level) count(*)' -d 'time=2024-01-02Z'
     *
     * {
     *   "status": "success",
     *   "data": {
     *     "resultType": "vector",
     *     "result": [
     *       {
     *         "metric": {
     *           "__name__": "count(*)",
     *           "level": "info"
     *         },
     *         "value": [
     *           1704153600,
     *           "20395342"
     *         ]
     *       },
     *       {
     *         "metric": {
     *           "__name__": "count(*)",
     *           "level": "warn"
     *         },
     *         "value": [
     *           1704153600,
     *           "1239222"
     *         ]
     *       },
     *       {
     *         "metric": {
     *           "__name__": "count(*)",
     *           "level": "error"
     *         },
     *         "value": [
     *           1704153600,
     *           "832"
     *         ]
     *       },
     *     ]
     *   }
     * }
     */
    Mono<LogStats> statsVector(String ql);

    Mono<LogStats> statsRange(String ql);

}
