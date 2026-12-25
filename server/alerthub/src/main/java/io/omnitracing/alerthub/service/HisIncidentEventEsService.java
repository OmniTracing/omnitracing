package io.omnitracing.alerthub.service;

import io.omnitracing.alerthub.common.bo.req.AlertAggregationReqBO;
import org.elasticsearch.search.aggregations.bucket.histogram.Histogram;

import java.util.List;

/**
 * @date 2025/2/24
 * @description
 */
public interface HisIncidentEventEsService {

    /**
     * 统计告警事件总数
     *
     * @param alertAggregationReqBO
     * @return
     */
    Long countIncidentEventRecords(AlertAggregationReqBO alertAggregationReqBO);

    /**
     * 查询每日告警事件总数
     *
     * @param alertAggregationReqBO
     * @return
     */
    List<? extends Histogram.Bucket> queryDailyEventCountFromEs(AlertAggregationReqBO alertAggregationReqBO);

}
