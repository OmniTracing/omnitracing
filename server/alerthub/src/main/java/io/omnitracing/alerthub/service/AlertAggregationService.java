package io.omnitracing.alerthub.service;

import io.omnitracing.alerthub.common.bo.req.AlertAggregationReqBO;
import io.omnitracing.alerthub.common.bo.resp.AlertChartRespBO;
import io.omnitracing.alerthub.common.bo.resp.AlertIndicatorRespBO;
import io.omnitracing.alerthub.model.BasePageData;
import io.omnitracing.alerthub.web.controller.req.AlertAggregationReqVO;
import io.omnitracing.alerthub.web.controller.resp.AlertUserIndicatorRespVO;
import io.omnitracing.alerthub.web.controller.resp.ServiceAvailabilityRatioRespVO;
import io.omnitracing.alerthub.web.controller.resp.TopFreqAlertRespVO;

import java.util.List;
import java.util.Map;

/**
 * @create 2024/2/26 15:02
 * @description 统计聚合service
 */
public interface AlertAggregationService {

    /**
     * 获取统计图数据
     *
     * @param alertAggregationReqBO
     * @return
     */
    AlertChartRespBO queryChartData(AlertAggregationReqBO alertAggregationReqBO);


    /**
     * 查询统计图指标数据
     *
     * @return
     */
    List<AlertIndicatorRespBO> queryIndicatorData(AlertAggregationReqBO alertAggregationReqBO);

    /**
     * 查询用户维度的指标数据
     *
     * @param alertAggregationReqBO
     * @return
     */
    BasePageData<AlertUserIndicatorRespVO> queryUserIndicator(AlertAggregationReqBO alertAggregationReqBO);

    /**
     * 查询服务可用率数据指标
     *
     * @param alertAggregationReqBO
     * @return
     */
    BasePageData<ServiceAvailabilityRatioRespVO> queryAvailabilityRatio(AlertAggregationReqBO alertAggregationReqBO);

    /**
     * 查询发生次数 top topK 的告警信息
     * @param alertAggregationReqVO
     * @return
     */
    List<TopFreqAlertRespVO> queryTopFreqAlert(AlertAggregationReqVO alertAggregationReqVO);

}
