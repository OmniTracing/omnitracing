package io.omnitracing.alerthub.service.impl;

import io.omnitracing.alerthub.common.bo.req.AlertAggregationReqBO;
import io.omnitracing.alerthub.config.ApolloApplicationConfig;
import io.omnitracing.alerthub.service.HisIncidentEventEsService;
import io.omnitracing.alerthub.util.DateUtil;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.elasticsearch.action.search.SearchRequest;
import org.elasticsearch.action.search.SearchResponse;
import org.elasticsearch.client.RequestOptions;
import org.elasticsearch.client.RestHighLevelClient;
import org.elasticsearch.client.core.CountRequest;
import org.elasticsearch.client.core.CountResponse;
import org.elasticsearch.index.query.*;
import org.elasticsearch.search.aggregations.AggregationBuilders;
import org.elasticsearch.search.aggregations.Aggregations;
import org.elasticsearch.search.aggregations.bucket.histogram.DateHistogramAggregationBuilder;
import org.elasticsearch.search.aggregations.bucket.histogram.DateHistogramInterval;
import org.elasticsearch.search.aggregations.bucket.histogram.Histogram;
import org.elasticsearch.search.aggregations.bucket.histogram.ParsedDateHistogram;
import org.elasticsearch.search.builder.SearchSourceBuilder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.*;

/**
 * @date 2025/2/24
 * @description
 */
@Service
@Slf4j
public class HisIncidentEventEsServiceImpl implements HisIncidentEventEsService {

    @Autowired
    private RestHighLevelClient client;
    @Autowired
    private ApolloApplicationConfig apolloApplicationConfig;

    @Override
    public Long countIncidentEventRecords(AlertAggregationReqBO alertAggregationReqBO) {
        try {
            SearchSourceBuilder sourceBuilder = new SearchSourceBuilder();
            BoolQueryBuilder boolQuery = new BoolQueryBuilder();

            // 业务组控制
            if(CollectionUtils.isNotEmpty(alertAggregationReqBO.getBizGroupIdList())) {
                TermsQueryBuilder termsQuery = new TermsQueryBuilder("groupId", alertAggregationReqBO.getBizGroupIdList());
                boolQuery.must(termsQuery);
            }

            String startDate = DateUtil.formatDate(new Date(alertAggregationReqBO.getStartTime() * 1000));
            String endDate = DateUtil.formatDate(new Date(alertAggregationReqBO.getEndTime() * 1000));
            // 查询时间范围
            RangeQueryBuilder startTimeRangeQuery = new RangeQueryBuilder("createAt")
                    .gte(startDate)
                    .lte(endDate);
            boolQuery.must(startTimeRangeQuery);

            sourceBuilder.query(boolQuery);

            CountRequest countRequest = new CountRequest(apolloApplicationConfig.getAlertHubEventIndexName());
            countRequest.source(sourceBuilder);
            CountResponse countResponse = client.count(countRequest, RequestOptions.DEFAULT);
            long count = countResponse.getCount();
            log.info("countIncidentEventRecords:{}", count);
            return count;
        } catch (Exception e) {
            log.error("query incident es error:", e);
        }
        return null;
    }

    @Override
    public List<? extends Histogram.Bucket> queryDailyEventCountFromEs(AlertAggregationReqBO alertAggregationReqBO) {
        boolean isAllGroupMatch = alertAggregationReqBO.isAllGroupQuery();
        String beginTimeStr = DateUtil.formatDate(new Date(alertAggregationReqBO.getStartTime() * 1000));
        String endTimeStr = DateUtil.formatDate(new Date(alertAggregationReqBO.getEndTime() * 1000));
        BoolQueryBuilder multiBoolQueryBuilder = QueryBuilders.boolQuery();
        multiBoolQueryBuilder.must(QueryBuilders.rangeQuery("createAt").gte(beginTimeStr).lte(endTimeStr));
        //具体业务组的查询
        if (!isAllGroupMatch) {
            multiBoolQueryBuilder.must(QueryBuilders.termsQuery("groupId", alertAggregationReqBO.getBizGroupIdList()));
        }
        DateHistogramAggregationBuilder dateHistogramAggregationBuilder = AggregationBuilders.dateHistogram("daily_event_count").field("createAt").fixedInterval(DateHistogramInterval.DAY);
        SearchSourceBuilder searchSourceBuilder = new SearchSourceBuilder();
        searchSourceBuilder.aggregation(dateHistogramAggregationBuilder);
        searchSourceBuilder.query(multiBoolQueryBuilder);
        searchSourceBuilder.size(0);
        SearchRequest searchRequest = new SearchRequest();
        searchRequest.source(searchSourceBuilder);
        searchRequest.indices(apolloApplicationConfig.getAlertHubEventIndexName());
        try {
            SearchResponse response = client.search(searchRequest, RequestOptions.DEFAULT);
            Aggregations aggregations = response.getAggregations();
            ParsedDateHistogram parsedDateHistogram = aggregations.get("daily_event_count");
            List<? extends Histogram.Bucket> buckets = parsedDateHistogram.getBuckets();
            return buckets;
        }catch (Exception e) {
            log.error("es query error:",e);
        }
        return Collections.emptyList();
    }

}
