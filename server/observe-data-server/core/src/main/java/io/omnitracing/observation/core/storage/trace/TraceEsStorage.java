package io.omnitracing.observation.core.storage.trace;

import io.omnitracing.observation.core.model.trace.LLMConversationIdReq;
import io.omnitracing.observation.core.model.trace.TagFilter;
import io.omnitracing.observation.core.model.trace.TraceBriefInfo;
import io.omnitracing.observation.core.model.trace.TraceDetail;
import io.omnitracing.observation.core.model.trace.TraceQueryResult;
import io.omnitracing.observation.core.model.trace.TraceSpanQueryRequest;
import lombok.extern.slf4j.Slf4j;
import org.apache.lucene.search.join.ScoreMode;
import org.elasticsearch.action.search.SearchRequest;
import org.elasticsearch.action.search.SearchResponse;
import org.elasticsearch.client.RequestOptions;
import org.elasticsearch.client.RestHighLevelClient;
import org.elasticsearch.index.query.BoolQueryBuilder;
import org.elasticsearch.index.query.NestedQueryBuilder;
import org.elasticsearch.index.query.QueryBuilders;
import org.elasticsearch.index.query.RangeQueryBuilder;
import org.elasticsearch.search.SearchHit;
import org.elasticsearch.search.aggregations.AggregationBuilders;
import org.elasticsearch.search.aggregations.bucket.composite.CompositeAggregation;
import org.elasticsearch.search.aggregations.bucket.composite.CompositeAggregationBuilder;
import org.elasticsearch.search.aggregations.bucket.composite.CompositeValuesSourceBuilder;
import org.elasticsearch.search.aggregations.bucket.composite.TermsValuesSourceBuilder;
import org.elasticsearch.search.aggregations.bucket.nested.Nested;
import org.elasticsearch.search.aggregations.bucket.terms.Terms;
import org.elasticsearch.search.builder.SearchSourceBuilder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.util.*;
import java.util.stream.Collectors;

/**
 * @create 2026/4/2 10:55
 * @description 查询es上trace span数据
 */
@Service
@Slf4j
public class TraceEsStorage implements TraceStorage {

    @Autowired
    private RestHighLevelClient restHighLevelClient;

    @Value("${elasticsearch.trace.index:jaeger-span-*}")
    private String traceIndex;

    /**
     * 根据查询条件获取 trace 概要信息列表
     * @param request 查询参数
     * @return TraceQueryResult 包含 trace 概要信息和分页游标
     */
    public TraceQueryResult queryTraceBriefList(TraceSpanQueryRequest request) {
        try {
            // 查询符合条件的 traceId 列表（使用 composite 聚合，支持游标分页）
            TraceIdSearchResult traceIdResult = searchDistinctTraceIds(request);
            List<String> traceIds = traceIdResult.traceIds;
            if (CollectionUtils.isEmpty(traceIds)) {
                log.info("未查询到符合条件的 traceId");
                return new TraceQueryResult();
            }

            // 根据 traceId 列表查出每条 trace 的所有 span
            List<Map<String, Object>> allSpans = searchSpansByTraceIds(traceIds);

            // 按 traceId 分组，计算每条 trace 的概要信息
            LinkedHashMap<String, TraceBriefInfo> traces = buildTraceBriefMap(traceIds, allSpans);
            return new TraceQueryResult(traces, traceIdResult.nextCursor);
        } catch (IOException e) {
            log.error("查询trace概要信息异常, request={}", request, e);
            throw new RuntimeException("查询trace概要信息失败", e);
        }
    }

    /**
     * 根据 traceId 获取 trace 详情（包含所有 span 和 process 信息）
     * 返回 Jaeger UI 格式的数据结构
     *
     * @param traceId traceId
     * @return TraceDetail Jaeger 格式的 trace 详情
     */
    @Override
    @SuppressWarnings("unchecked")
    public TraceDetail queryTraceDetail(String traceId) {
        try {
            SearchSourceBuilder sourceBuilder = new SearchSourceBuilder();

            // 按 traceID 精确匹配，使用 constantScoreQuery 禁用评分
            sourceBuilder.query(QueryBuilders.constantScoreQuery(QueryBuilders.termQuery("traceID", traceId)));

            // span 数量上限 1000
            sourceBuilder.size(1000);

            // 不需要精确统计总命中数
            sourceBuilder.trackTotalHitsUpTo(0);

            SearchRequest searchRequest = new SearchRequest(traceIndex);
            searchRequest.source(sourceBuilder);

            log.info("queryTraceDetail 查询DSL: {}", sourceBuilder.toString());

            SearchResponse response = restHighLevelClient.search(searchRequest, RequestOptions.DEFAULT);

            TraceDetail traceDetail = new TraceDetail();
            traceDetail.setTraceID(traceId);

            // 用于 process 去重：serviceName+tags 的组合 -> processID
            Map<String, String> processKeyToId = new LinkedHashMap<>();
            Map<String, Object> processes = new LinkedHashMap<>();
            int processCounter = 0;

            List<Map<String, Object>> spanList = new ArrayList<>();

            for (SearchHit hit : response.getHits().getHits()) {
                Map<String, Object> source = hit.getSourceAsMap();

                // 提取 process 信息，分配 processID
                Map<String, Object> process = (Map<String, Object>) source.get("process");
                String processID = "p1"; // 默认值
                if (process != null) {
                    // 用 serviceName 作为 process 去重的 key
                    String serviceName = (String) process.get("serviceName");
                    String processKey = serviceName != null ? serviceName : "unknown";

                    if (!processKeyToId.containsKey(processKey)) {
                        processCounter++;
                        processID = "p" + processCounter;
                        processKeyToId.put(processKey, processID);
                        processes.put(processID, process);
                    } else {
                        processID = processKeyToId.get(processKey);
                    }
                }

                // 构建 span 对象（移除 process 字段，替换为 processID）
                Map<String, Object> span = new LinkedHashMap<>();
                span.put("traceID", source.get("traceID"));
                span.put("spanID", source.get("spanID"));
                span.put("operationName", source.get("operationName"));
                span.put("references", source.getOrDefault("references", Collections.emptyList()));
                span.put("startTime", source.get("startTime"));
                span.put("duration", source.get("duration"));
                span.put("tags", source.getOrDefault("tags", Collections.emptyList()));
                span.put("logs", source.getOrDefault("logs", Collections.emptyList()));
                span.put("processID", processID);
                span.put("warnings", null);

                spanList.add(span);
            }

            traceDetail.setSpans(spanList);
            traceDetail.setProcesses(processes);

            return traceDetail;
        } catch (IOException e) {
            log.error("查询trace详情异常, traceId={}", traceId, e);
            throw new RuntimeException("查询trace详情失败", e);
        }
    }

    /**
     * searchDistinctTraceIds 的内部返回结果
     */
    private static class TraceIdSearchResult {
        List<String> traceIds;
        String nextCursor;

        TraceIdSearchResult(List<String> traceIds, String nextCursor) {
            this.traceIds = traceIds;
            this.nextCursor = nextCursor;
        }
    }

    /**
     * 根据查询条件搜索去重的 traceId 列表
     * 使用 composite 聚合按 traceID 分桶，支持游标分页（参考 Jaeger Go 服务的 findTraceIDs 实现）
     *
     * @param request 查询参数
     * @return TraceIdSearchResult 包含 traceId 列表和下一页游标
     */
    private TraceIdSearchResult searchDistinctTraceIds(TraceSpanQueryRequest request) throws IOException {
        SearchSourceBuilder sourceBuilder = new SearchSourceBuilder();

        // 构建过滤条件
        BoolQueryBuilder boolQuery = buildBoolQuery(request);
        sourceBuilder.query(boolQuery);

        // 不需要返回文档，只需要聚合结果
        sourceBuilder.size(0);

        // composite 聚合按 traceID 分桶，支持 after 游标分页
        List<CompositeValuesSourceBuilder<?>> sources = new ArrayList<>();
        sources.add(new TermsValuesSourceBuilder("traceID").field("traceID"));

        CompositeAggregationBuilder compositeAgg = AggregationBuilders
                .composite("trace_ids", sources)
                .size(request.getLimit());

        // 如果有游标，设置 after 参数实现翻页
        if (StringUtils.hasText(request.getCursor())) {
            Map<String, Object> afterKey = new HashMap<>();
            afterKey.put("traceID", request.getCursor());
            compositeAgg.aggregateAfter(afterKey);
        }

        sourceBuilder.aggregation(compositeAgg);

        SearchRequest searchRequest = new SearchRequest(traceIndex);
        searchRequest.source(sourceBuilder);

        log.info("searchDistinctTraceIds 查询DSL: {}", sourceBuilder.toString());

        SearchResponse response = restHighLevelClient.search(searchRequest, RequestOptions.DEFAULT);

        // 从 composite 聚合结果中提取 traceId 列表和下一页游标
        CompositeAggregation compositeResult = response.getAggregations().get("trace_ids");

        List<String> traceIds = new ArrayList<>();
        for (CompositeAggregation.Bucket bucket : compositeResult.getBuckets()) {
            traceIds.add((String) bucket.getKey().get("traceID"));
        }

        // 提取下一页游标（afterKey），如果没有更多数据则为 null
        String nextCursor = null;
        Map<String, Object> afterKey = compositeResult.afterKey();
        if (afterKey != null && !compositeResult.getBuckets().isEmpty()) {
            // 只有当返回的桶数量等于 limit 时，才认为可能有下一页
            if (compositeResult.getBuckets().size() >= request.getLimit()) {
                nextCursor = (String) afterKey.get("traceID");
            }
        }

        return new TraceIdSearchResult(traceIds, nextCursor);
    }

    /**
     * 根据 traceId 列表查出每条 trace 的所有 span
     *
     * @param traceIds traceId 列表
     * @return span 文档列表
     */
    private List<Map<String, Object>> searchSpansByTraceIds(List<String> traceIds) throws IOException {
        SearchSourceBuilder sourceBuilder = new SearchSourceBuilder();

        // 按 traceID 列表过滤，使用 constantScoreQuery 禁用评分
        sourceBuilder.query(QueryBuilders.constantScoreQuery(QueryBuilders.termsQuery("traceID", traceIds)));

        sourceBuilder.size(traceIds.size() * 200);

        // 不需要精确统计总命中数
        sourceBuilder.trackTotalHitsUpTo(0);

        // 只返回需要的字段，减少数据传输
        sourceBuilder.fetchSource(new String[]{
                "traceID", "spanID", "operationName", "startTime", "startTimeMillis",
                "duration", "tags", "process.serviceName", "references"
        }, null);

        SearchRequest searchRequest = new SearchRequest(traceIndex);
        searchRequest.source(sourceBuilder);

        SearchResponse response = restHighLevelClient.search(searchRequest, RequestOptions.DEFAULT);

        List<Map<String, Object>> spans = new ArrayList<>();
        for (SearchHit hit : response.getHits().getHits()) {
            spans.add(hit.getSourceAsMap());
        }
        return spans;
    }

    /**
     * 按 traceId 分组，计算每条 trace 的概要信息
     *
     * @param orderedTraceIds 有序的 traceId 列表（保持第一步查询的排序）
     * @param allSpans        所有 span 文档
     * @return traceId -> TraceBriefInfo 的有序 Map
     */
    private LinkedHashMap<String, TraceBriefInfo> buildTraceBriefMap(List<String> orderedTraceIds,
                                                                     List<Map<String, Object>> allSpans) {
        // 按 traceID 分组
        Map<String, List<Map<String, Object>>> spansByTrace = allSpans.stream()
                .collect(Collectors.groupingBy(span -> (String) span.get("traceID")));

        // 按第一步查询的顺序构建结果
        LinkedHashMap<String, TraceBriefInfo> result = new LinkedHashMap<>();
        for (String traceId : orderedTraceIds) {
            List<Map<String, Object>> spans = spansByTrace.get(traceId);
            if (CollectionUtils.isEmpty(spans)) {
                continue;
            }
            TraceBriefInfo briefInfo = buildTraceBriefInfo(traceId, spans);
            result.put(traceId, briefInfo);
        }
        return result;
    }

    /**
     * 根据一条 trace 的所有 span 计算概要信息（简单统计，不串层级关系）
     *
     * @param traceId traceId
     * @param spans   该 trace 下的所有 span
     * @return TraceBriefInfo
     */
    private TraceBriefInfo buildTraceBriefInfo(String traceId, List<Map<String, Object>> spans) {
        TraceBriefInfo info = new TraceBriefInfo();
        info.setTraceId(traceId);

        // 1. 找到 startTime 最早的 span，作为入口 span
        Map<String, Object> earliestSpan = spans.stream()
                .min(Comparator.comparingLong(s -> toLong(s.get("startTime"))))
                .orElse(null);

        // 2. api：最早 span 的 operationName
        info.setApi(earliestSpan != null ? (String) earliestSpan.get("operationName") : "unknown");

        // 3. startTime：最早 span 的 startTimeMillis（毫秒）
        if (earliestSpan != null) {
            info.setStartTime(toLong(earliestSpan.get("startTimeMillis")));
        }

        // 4. duration：整条 trace 的时间跨度（微秒）
        //    = max(startTime + duration) - min(startTime)
        long minStartTime = Long.MAX_VALUE;
        long maxEndTime = Long.MIN_VALUE;
        for (Map<String, Object> span : spans) {
            long st = toLong(span.get("startTime"));
            long dur = toLong(span.get("duration"));
            minStartTime = Math.min(minStartTime, st);
            maxEndTime = Math.max(maxEndTime, st + dur);
        }
        info.setDuration(maxEndTime - minStartTime);

        // 5. success：检查所有 span 的 tags 中是否有 error=true
        info.setSuccess(checkSuccess(spans));

        // 7. serviceCount：统计每个服务的 span 数量
        info.setServiceCount(countServices(spans));

        return info;
    }

    /**
     * 检查 trace 是否成功（所有 span 的 tags 中没有 error=true 或 otel.status_code=ERROR）
     */
    @SuppressWarnings("unchecked")
    private boolean checkSuccess(List<Map<String, Object>> spans) {
        for (Map<String, Object> span : spans) {
            List<Map<String, Object>> tags = (List<Map<String, Object>>) span.get("tags");
            if (CollectionUtils.isEmpty(tags)) {
                continue;
            }
            for (Map<String, Object> tag : tags) {
                String key = (String) tag.get("key");
                String value = String.valueOf(tag.get("value"));
                // Jaeger 的 error tag
                if ("error".equals(key) && "true".equalsIgnoreCase(value)) {
                    return false;
                }
                // OTel 的 status_code
                if ("otel.status_code".equals(key) && "ERROR".equalsIgnoreCase(value)) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * 统计每个服务的 span 数量
     */
    @SuppressWarnings("unchecked")
    private Map<String, Integer> countServices(List<Map<String, Object>> spans) {
        Map<String, Integer> serviceCount = new LinkedHashMap<>();
        for (Map<String, Object> span : spans) {
            Map<String, Object> process = (Map<String, Object>) span.get("process");
            if (process != null) {
                String serviceName = (String) process.get("serviceName");
                if (StringUtils.hasText(serviceName)) {
                    serviceCount.merge(serviceName, 1, Integer::sum);
                }
            }
        }
        return serviceCount;
    }

    // ======================== 查询条件构建 ========================

    /**
     * 构建 Bool 查询条件（适配 Jaeger ES 文档结构）
     *
     * @param request 查询参数
     * @return BoolQueryBuilder
     */
    private BoolQueryBuilder buildBoolQuery(TraceSpanQueryRequest request) {
        BoolQueryBuilder boolQuery = QueryBuilders.boolQuery();

        // 1. namespace 过滤：存储在 process.tags 中，key=service.namespace
        if (StringUtils.hasText(request.getNamespace())) {
            boolQuery.filter(buildNestedTagQuery("process.tags", "service.namespace", request.getNamespace()));
        }

        // 2. service_name 过滤：存储在 process.serviceName
        if (StringUtils.hasText(request.getServiceName())) {
            boolQuery.filter(QueryBuilders.termQuery("process.serviceName", request.getServiceName()));
        }

        // 3. span_name 过滤：存储在 operationName
        if (StringUtils.hasText(request.getSpanName())) {
            boolQuery.filter(QueryBuilders.termQuery("operationName", request.getSpanName()));
        }

        // 4. 时间范围过滤（startTimeMillis 字段，毫秒时间戳）
        if (request.getStartTime() != null || request.getEndTime() != null) {
            RangeQueryBuilder timeRange = QueryBuilders.rangeQuery("startTimeMillis");
            if (request.getStartTime() != null) {
                timeRange.gte(request.getStartTime());
            }
            if (request.getEndTime() != null) {
                timeRange.lte(request.getEndTime());
            }
            boolQuery.filter(timeRange);
        }

        // 5. duration 耗时范围过滤
        // 请求参数单位是毫秒，Jaeger ES 中 duration 字段单位是微秒，需要 ×1000 转换
        if (request.getDurationGte() != null || request.getDurationLte() != null) {
            RangeQueryBuilder durationRange = QueryBuilders.rangeQuery("duration");
            if (request.getDurationGte() != null) {
                durationRange.gte(request.getDurationGte() * 1000);
            }
            if (request.getDurationLte() != null) {
                durationRange.lte(request.getDurationLte() * 1000);
            }
            boolQuery.filter(durationRange);
        }

        // 6. tags 过滤条件
        // Jaeger ES 中 tag 分布在多个 nested 字段中：tags、process.tags、logs.fields
        // 需要同时查询这些字段，使用 should（OR）组合，任一字段匹配即可
        if (!CollectionUtils.isEmpty(request.getTags())) {
            for (TagFilter tag : request.getTags()) {
                if (StringUtils.hasText(tag.getName()) && !CollectionUtils.isEmpty(tag.getValues())) {
                    if (tag.getValues().size() == 1) {
                        boolQuery.filter(buildTagQuery(tag.getName(), tag.getValues().get(0)));
                    } else {
                        boolQuery.filter(buildTagMultiValueQuery(tag.getName(), tag.getValues()));
                    }
                }
            }
        }

        return boolQuery;
    }

    /**
     * Jaeger ES 中 tag 分布在多个 nested 字段中，查询时需要同时搜索所有字段
     * 参考 Go 服务的 buildTagQuery 实现
     */
    private static final String[] NESTED_TAG_FIELDS = {"tags", "process.tags", "logs.fields"};

    /**
     * 构建跨多个 nested 字段的 tag 查询（单值）
     * 同时查询 tags、process.tags、logs.fields，任一字段匹配即可（should/OR）
     *
     * @param key   tag 的 key
     * @param value tag 的 value
     * @return BoolQueryBuilder（should 组合）
     */
    private BoolQueryBuilder buildTagQuery(String key, String value) {
        BoolQueryBuilder shouldQuery = QueryBuilders.boolQuery();
        for (String path : NESTED_TAG_FIELDS) {
            shouldQuery.should(buildNestedTagQuery(path, key, value));
        }
        // minimumShouldMatch=1 表示至少匹配一个字段
        shouldQuery.minimumShouldMatch(1);
        return shouldQuery;
    }

    /**
     * 构建跨多个 nested 字段的 tag 查询（多值，OR 关系）
     * 同时查询 tags、process.tags、logs.fields，任一字段匹配即可
     *
     * @param key    tag 的 key
     * @param values tag 的 value 列表
     * @return BoolQueryBuilder（should 组合）
     */
    private BoolQueryBuilder buildTagMultiValueQuery(String key, List<String> values) {
        BoolQueryBuilder shouldQuery = QueryBuilders.boolQuery();
        for (String path : NESTED_TAG_FIELDS) {
            shouldQuery.should(buildNestedTagMultiValueQuery(path, key, values));
        }
        shouldQuery.minimumShouldMatch(1);
        return shouldQuery;
    }

    /**
     * 构建单个 nested 字段的 tag 精确匹配查询（单值）
     * 适配 Jaeger 的 tags 结构: [{key: "xxx", value: "yyy", type: "string"}]
     *
     * @param path  nested 路径（"tags"、"process.tags" 或 "logs.fields"）
     * @param key   tag 的 key
     * @param value tag 的 value
     * @return NestedQueryBuilder
     */
    private NestedQueryBuilder buildNestedTagQuery(String path, String key, String value) {
        BoolQueryBuilder tagBool = QueryBuilders.boolQuery()
                .must(QueryBuilders.termQuery(path + ".key", key))
                .must(QueryBuilders.termQuery(path + ".value", value));
        return QueryBuilders.nestedQuery(path, tagBool, ScoreMode.None);
    }

    /**
     * 构建单个 nested 字段的 tag 多值匹配查询（OR 关系）
     *
     * @param path   nested 路径
     * @param key    tag 的 key
     * @param values tag 的 value 列表
     * @return NestedQueryBuilder
     */
    private NestedQueryBuilder buildNestedTagMultiValueQuery(String path, String key, List<String> values) {
        BoolQueryBuilder tagBool = QueryBuilders.boolQuery()
                .must(QueryBuilders.termQuery(path + ".key", key))
                .must(QueryBuilders.termsQuery(path + ".value", values));
        return QueryBuilders.nestedQuery(path, tagBool, ScoreMode.None);
    }

    /**
     * 获取指定 namespace 和 serviceName 下的所有 tag key 列表
     * 参考 Go 服务的 ListTagKey 实现：
     * 1. 只统计最近 1 小时内的数据，避免数据量过大导致超时
     * 2. 使用 nested 聚合对 tags.key 进行 terms 聚合
     *
     * @param namespace   命名空间
     * @param serviceName 服务名称
     * @return tag key 列表
     */
    @Override
    public List<String> listTagKeys(String namespace, String serviceName) {
        if (!StringUtils.hasText(serviceName)) {
            return Collections.emptyList();
        }

        try {
            SearchSourceBuilder sourceBuilder = new SearchSourceBuilder();

            // 构建查询条件
            BoolQueryBuilder boolQuery = QueryBuilders.boolQuery();

            // 只统计最近 1 小时内的数据，避免数据量过大导致超时
            long startTime = System.currentTimeMillis() - 3600_000L;
            boolQuery.filter(QueryBuilders.rangeQuery("startTimeMillis").gte(startTime));

            // namespace 过滤：存储在 process.tags 中，key=service.namespace
            if (StringUtils.hasText(namespace)) {
                boolQuery.filter(buildNestedTagQuery("process.tags", "service.namespace", namespace));
            }

            // serviceName 过滤
            boolQuery.filter(QueryBuilders.termQuery("process.serviceName", serviceName));

            sourceBuilder.query(boolQuery);

            // 不需要返回文档，只需要聚合结果
            sourceBuilder.size(0);

            // 对三个 nested 路径分别做聚合：tags、process.tags、logs.fields
            // 1. span 级别的 tag
            sourceBuilder.aggregation(
                    AggregationBuilders.nested("nested_span_tags", "tags")
                            .subAggregation(
                                    AggregationBuilders.terms("group_by_tag_key")
                                            .field("tags.key")
                                            .size(100)
                            )
            );
            // 2. process 级别的 tag
            sourceBuilder.aggregation(
                    AggregationBuilders.nested("nested_process_tags", "process.tags")
                            .subAggregation(
                                    AggregationBuilders.terms("group_by_tag_key")
                                            .field("process.tags.key")
                                            .size(100)
                            )
            );
            // 3. logs 级别的 tag
            sourceBuilder.aggregation(
                    AggregationBuilders.nested("nested_log_tags", "logs.fields")
                            .subAggregation(
                                    AggregationBuilders.terms("group_by_tag_key")
                                            .field("logs.fields.key")
                                            .size(100)
                            )
            );

            SearchRequest searchRequest = new SearchRequest(traceIndex);
            searchRequest.source(sourceBuilder);

            log.info("listTagKeys 查询DSL: {}", sourceBuilder.toString());

            SearchResponse response = restHighLevelClient.search(searchRequest, RequestOptions.DEFAULT);

            // 从三个 nested 聚合中提取 tag key，合并去重
            Set<String> tagKeySet = new LinkedHashSet<>();
            String[] nestedAggNames = {"nested_span_tags", "nested_process_tags", "nested_log_tags"};
            for (String aggName : nestedAggNames) {
                Nested nestedAgg = response.getAggregations().get(aggName);
                if (nestedAgg == null) {
                    continue;
                }
                Terms termsAgg = nestedAgg.getAggregations().get("group_by_tag_key");
                if (termsAgg == null) {
                    continue;
                }
                for (Terms.Bucket bucket : termsAgg.getBuckets()) {
                    String key = bucket.getKeyAsString();
                    if (StringUtils.hasText(key)) {
                        tagKeySet.add(key);
                    }
                }
            }

            return new ArrayList<>(tagKeySet);
        } catch (IOException e) {
            log.error("查询tag key列表异常, namespace={}, serviceName={}", namespace, serviceName, e);
            throw new RuntimeException("查询tag key列表失败", e);
        }
    }

    @Override
    public Map<String, Object> queryLlmConversationIds(LLMConversationIdReq request) {
        Map<String, Object> empty = new LinkedHashMap<>();
        empty.put("conversation_ids", Collections.emptyList());
        empty.put("next_cursor", null);
        if (request == null || !StringUtils.hasText(request.getServiceName())) {
            return empty;
        }
        int limit = request.getLimit() > 0 ? Math.min(request.getLimit(), 200) : 20;
        try {
            SearchSourceBuilder source = buildConversationIdQuery(request, limit);
            SearchRequest searchRequest = new SearchRequest(traceIndex).source(source);
            SearchResponse response = restHighLevelClient.search(searchRequest, RequestOptions.DEFAULT);
            return extractConversationIds(response, limit);
        } catch (IOException e) {
            log.warn("queryLlmConversationIds failed, returning empty list: {}", e.getMessage());
            return empty;
        }
    }

    private SearchSourceBuilder buildConversationIdQuery(LLMConversationIdReq request, int limit) {
        BoolQueryBuilder boolQuery = QueryBuilders.boolQuery();
        boolQuery.filter(QueryBuilders.termQuery("process.serviceName", request.getServiceName()));
        if (StringUtils.hasText(request.getNamespace())) {
            boolQuery.filter(buildNestedTagQuery("process.tags", "service.namespace", request.getNamespace()));
        }
        if (request.getStartTime() > 0 && request.getEndTime() >= request.getStartTime()) {
            boolQuery.filter(QueryBuilders.rangeQuery("startTimeMillis")
                    .gte(request.getStartTime())
                    .lte(request.getEndTime()));
        }
        BoolQueryBuilder keyMatch = QueryBuilders.boolQuery()
                .should(QueryBuilders.termQuery("tags.key", "gen_ai.conversation.id"))
                .should(QueryBuilders.termQuery("tags.key", "llm.conversation.id"))
                .minimumShouldMatch(1);
        return new SearchSourceBuilder()
                .query(boolQuery)
                .size(0)
                .aggregation(AggregationBuilders.nested("llm_tags", "tags")
                        .subAggregation(AggregationBuilders.filter("conv_filter", keyMatch)
                                .subAggregation(AggregationBuilders.terms("conv_ids")
                                        .field("tags.value")
                                        .size(limit))));
    }

    private Map<String, Object> extractConversationIds(SearchResponse response, int limit) {
        List<String> ids = collectBucketKeys(findConversationTerms(response));
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("conversation_ids", ids);
        result.put("next_cursor", ids.size() >= limit ? ids.get(ids.size() - 1) : null);
        return result;
    }

    private Terms findConversationTerms(SearchResponse response) {
        if (response.getAggregations() == null) {
            return null;
        }
        Nested nested = response.getAggregations().get("llm_tags");
        if (nested == null) {
            return null;
        }
        org.elasticsearch.search.aggregations.bucket.filter.Filter filtered =
                nested.getAggregations().get("conv_filter");
        return filtered != null ? filtered.getAggregations().get("conv_ids") : null;
    }

    private List<String> collectBucketKeys(Terms terms) {
        if (terms == null) {
            return Collections.emptyList();
        }
        List<String> ids = new ArrayList<>();
        for (Terms.Bucket bucket : terms.getBuckets()) {
            String val = bucket.getKeyAsString();
            if (StringUtils.hasText(val)) {
                ids.add(val);
            }
        }
        return ids;
    }

    /**
     * long 类型安全转换
     */
    private long toLong(Object value) {
        if (value == null) {
            return 0L;
        }
        if (value instanceof Number) {
            return ((Number) value).longValue();
        }
        try {
            return Long.parseLong(String.valueOf(value));
        } catch (NumberFormatException e) {
            return 0L;
        }
    }
}
