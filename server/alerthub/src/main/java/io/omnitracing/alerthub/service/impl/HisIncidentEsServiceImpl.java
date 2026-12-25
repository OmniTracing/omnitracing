package io.omnitracing.alerthub.service.impl;

import io.omnitracing.alerthub.common.bo.req.AlertAggregationReqBO;
import io.omnitracing.alerthub.config.ApolloApplicationConfig;
import io.omnitracing.alerthub.service.HisIncidentEsService;
import io.omnitracing.alerthub.web.controller.req.AlertAggregationReqVO;
import io.omnitracing.alerthub.web.controller.resp.TopFreqAlertRespVO;
import lombok.extern.slf4j.Slf4j;
import org.elasticsearch.action.search.SearchRequest;
import org.elasticsearch.action.search.SearchResponse;
import org.elasticsearch.client.RequestOptions;
import org.elasticsearch.client.RestHighLevelClient;
import org.elasticsearch.client.core.CountRequest;
import org.elasticsearch.client.core.CountResponse;
import org.elasticsearch.index.query.*;
import org.elasticsearch.search.SearchHit;
import org.elasticsearch.search.aggregations.AggregationBuilders;
import org.elasticsearch.search.aggregations.Aggregations;
import org.elasticsearch.search.aggregations.bucket.histogram.Histogram;
import org.elasticsearch.search.aggregations.bucket.histogram.HistogramAggregationBuilder;
import org.elasticsearch.search.aggregations.bucket.histogram.ParsedHistogram;
import org.elasticsearch.search.aggregations.bucket.terms.Terms;
import org.elasticsearch.search.aggregations.bucket.terms.TermsAggregationBuilder;
import org.elasticsearch.search.aggregations.metrics.TopHits;
import org.elasticsearch.search.aggregations.metrics.TopHitsAggregationBuilder;
import org.elasticsearch.search.builder.SearchSourceBuilder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.*;

/**
 * @date 2025/2/21
 * @description 故障历史走es统计
 */
@Slf4j
@Service
public class HisIncidentEsServiceImpl implements HisIncidentEsService {

    @Autowired
    private RestHighLevelClient client;
    @Autowired
    private ApolloApplicationConfig apolloApplicationConfig;

    private final String TOP_FREQ_ALERT_TOP_HITS = "includeTitle";
    private final String TOP_FREQ_ALERT_COUNT_BY_HASH = "countByHash";
    private final String TOP_FREQ_ALERT_FIELD_TITLE = "title";

    /**
     * 统计故障记录条数
     * <p>
     * 替换：io.omnitracing.alerthub.repository.mapper.HisIncidentMapper#countRecordTime(List, long, long)
     */
    @Override
    public Long countIncidentRecords(AlertAggregationReqBO alertAggregationReqBO) {
        try {
            SearchSourceBuilder sourceBuilder = new SearchSourceBuilder();
            BoolQueryBuilder boolQuery = new BoolQueryBuilder();

            // 业务组控制
            TermsQueryBuilder termsQuery = new TermsQueryBuilder("groupId", alertAggregationReqBO.getBizGroupIdList());
            boolQuery.must(termsQuery);

            // 查询时间范围
            RangeQueryBuilder startTimeRangeQuery = new RangeQueryBuilder("startTime")
                    .gte(alertAggregationReqBO.getStartTime())
                    .lte(alertAggregationReqBO.getEndTime());
            boolQuery.must(startTimeRangeQuery);

            sourceBuilder.query(boolQuery);

            CountRequest countRequest = new CountRequest(apolloApplicationConfig.getAlertHubIncidentIndexName());
            countRequest.source(sourceBuilder);
            CountResponse countResponse = client.count(countRequest, RequestOptions.DEFAULT);
            long count = countResponse.getCount();
            log.info("countIncidentRecords:{}", count);
            return count;
        } catch (Exception e) {
            log.error("query incident es error:", e);
        }
        return null;
    }

    @Override
    public List<? extends Histogram.Bucket> queryDailyAlertCountFromEs(AlertAggregationReqBO alertAggregationReqBO) {
        long interval = 3600 * 24; //以天为间隔统计数据
        boolean isAllGroupMatch = alertAggregationReqBO.isAllGroupQuery();
        BoolQueryBuilder multiBoolQueryBuilder = QueryBuilders.boolQuery();
        multiBoolQueryBuilder.must(QueryBuilders.rangeQuery("startTime").gte(alertAggregationReqBO.getStartTime()).lte(alertAggregationReqBO.getEndTime()));
        HistogramAggregationBuilder histogramAggregationBuilder = AggregationBuilders.histogram("daily_alert_count").field("startTime").interval(interval);
        SearchSourceBuilder searchSourceBuilder = new SearchSourceBuilder();
        searchSourceBuilder.aggregation(histogramAggregationBuilder);
        //具体业务组的查询
        if (!isAllGroupMatch) {
            multiBoolQueryBuilder.must(QueryBuilders.termsQuery("groupId", alertAggregationReqBO.getBizGroupIdList()));
        }
        searchSourceBuilder.query(multiBoolQueryBuilder);
        searchSourceBuilder.size(0);
        SearchRequest searchRequest = new SearchRequest();
        searchRequest.source(searchSourceBuilder);
        searchRequest.indices(apolloApplicationConfig.getAlertHubIncidentIndexName());
        try {
            SearchResponse response = client.search(searchRequest, RequestOptions.DEFAULT);
            Aggregations aggregations = response.getAggregations();
            ParsedHistogram parsedHistogram = aggregations.get("daily_alert_count");
            List<? extends Histogram.Bucket> buckets = parsedHistogram.getBuckets();
            return buckets;
        }catch (Exception e) {
            log.error("es query error:",e);
        }
        return Collections.emptyList();
    }

    @Override
    public List<TopFreqAlertRespVO> queryTopFreqAlert(AlertAggregationReqVO alertAggregationReqVO) {
        List<TopFreqAlertRespVO> resultList = new ArrayList<>();
        try {
            SearchSourceBuilder sourceBuilder = new SearchSourceBuilder();
            sourceBuilder.size(0);
            BoolQueryBuilder boolQuery = new BoolQueryBuilder();

            // 创建时间范围筛选
            RangeQueryBuilder rangeQuery = new RangeQueryBuilder("startTime")
                    .gte(alertAggregationReqVO.getStartTime())
                    .lte(alertAggregationReqVO.getEndTime());
            boolQuery.must(rangeQuery);

            TermQueryBuilder termQuery = new TermQueryBuilder("groupId", alertAggregationReqVO.getBizGroupId());
            boolQuery.must(termQuery);
            sourceBuilder.query(boolQuery);

            // 主聚合：按 hash 字段分组
            TermsAggregationBuilder hashAgg = AggregationBuilders.terms(TOP_FREQ_ALERT_COUNT_BY_HASH)
                    .field("hash")
                    .size(10);

            // 子聚合：每个分组中获取 top hits（包含 title 字段）
            TopHitsAggregationBuilder titleAgg = AggregationBuilders.topHits(TOP_FREQ_ALERT_TOP_HITS)
                    .size(1)
                    .fetchSource(new String[]{TOP_FREQ_ALERT_FIELD_TITLE}, new String[]{});  // 只获取 title 字段

            // 将子聚合添加到主聚合
            hashAgg.subAggregation(titleAgg);

            // 按照title做聚合统计
            sourceBuilder.aggregation(hashAgg);
            SearchRequest searchRequest = new SearchRequest(apolloApplicationConfig.getAlertHubIncidentIndexName());
            searchRequest.source(sourceBuilder);
            SearchResponse searchResponse = client.search(searchRequest, RequestOptions.DEFAULT);
            Terms countByTitle = searchResponse.getAggregations().get(TOP_FREQ_ALERT_COUNT_BY_HASH);
            for (Terms.Bucket bucket : countByTitle.getBuckets()) {
                TopHits topHits = bucket.getAggregations().get(TOP_FREQ_ALERT_TOP_HITS);
                if (topHits==null  || topHits.getHits()==null || topHits.getHits().getHits().length==0) {
                    continue;
                }
                SearchHit searchHit = topHits.getHits().getHits()[0];
                if (searchHit.getSourceAsMap() ==null || !searchHit.getSourceAsMap().containsKey(TOP_FREQ_ALERT_FIELD_TITLE)) {
                    continue;
                }
                TopFreqAlertRespVO topFreqAlertRespVO = new TopFreqAlertRespVO();
                topFreqAlertRespVO.setCnt(bucket.getDocCount());
                topFreqAlertRespVO.setTitle(searchHit.getSourceAsMap().get(TOP_FREQ_ALERT_FIELD_TITLE).toString());
                resultList.add(topFreqAlertRespVO);
            }
        } catch (Exception e) {
            log.error("query error is :", e);
        }
        return resultList;
    }
}
