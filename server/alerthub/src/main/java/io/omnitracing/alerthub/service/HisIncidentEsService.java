package io.omnitracing.alerthub.service;

import io.omnitracing.alerthub.common.bo.req.AlertAggregationReqBO;
import io.omnitracing.alerthub.web.controller.req.AlertAggregationReqVO;
import io.omnitracing.alerthub.web.controller.resp.TopFreqAlertRespVO;
import org.elasticsearch.search.aggregations.bucket.histogram.Histogram;

import java.util.List;
import java.util.Map;

/**
 * @date 2025/2/24
 * @description
 */
public interface HisIncidentEsService {

    /**
     * 统计故障总数
     *
     * @param alertAggregationReqBO
     * @return
     */
    Long countIncidentRecords(AlertAggregationReqBO alertAggregationReqBO);

    /**
     * 统计每日故障总数
     *
     * @param alertAggregationReqBO
     * @return
     */
    List<? extends Histogram.Bucket> queryDailyAlertCountFromEs(AlertAggregationReqBO alertAggregationReqBO);

    /**
     * 查询故障的topK排行
     *
     * @param alertAggregationReqVO
     * @return
     */
    List<TopFreqAlertRespVO> queryTopFreqAlert(AlertAggregationReqVO alertAggregationReqVO);
}
