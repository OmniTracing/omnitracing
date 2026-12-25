package io.omnitracing.observation.core.service;

import io.omnitracing.observation.core.common.base.BaseResponse;
import io.omnitracing.observation.core.model.metric.MetricAlertPromQLRes;
import io.omnitracing.observation.core.web.request.MetricAlertRuleReq;
import io.omnitracing.observation.core.web.request.QueryAlertRuleMetricDataReq;
import io.omnitracing.observation.core.web.request.QueryMetricDataReq;
import io.omnitracing.observation.core.web.request.QueryMetricLabelValuesReq;
import io.omnitracing.observation.core.web.response.QueryMetricDataResp;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * @create 2025/10/16 19:44
 * @description TODO
 */
public interface QueryMetricDataService {

    /**
     * 通过注册指标组指标查询数据
     * @param req
     * @return
     */
    BaseResponse<QueryMetricDataResp> queryMetricData(QueryMetricDataReq req);

    /**
     * 生成指标prom ql
     */
    BaseResponse<String> genMetricPromQl(QueryMetricDataReq req);

    /**
     * 通过注册指标组指标查询数据点
     * @param req
     * @return
     */
    BaseResponse<QueryMetricDataResp> queryMetricSingleData(QueryMetricDataReq req);

    /**
     * 直接通过ql查询指标数据
     * @param ql
     * @param startTime
     * @param endTime
     * @param step
     * @return
     */
    BaseResponse<QueryMetricDataResp> queryMetricData(String ql, Long startTime, Long endTime, Integer step);

    /**
     * 直接通过ql查询指标数据点
     * @param ql
     * @param time
     * @return
     */
    BaseResponse<QueryMetricDataResp> queryMetricSingleData(String ql, Long time);

    /**
     * 获取target上报指标
     * @param targetId targetId
     * @param source 来源
     * @return
     */
    BaseResponse<List<String>> getReportedMetric(String targetId, String source);

    /**
     * 获取target 上报label
     * @param targetId targetId
     * @param metricNames 指标名，多个按,隔开
     * @return
     */
    BaseResponse<Map<String, List<String>>>  getReportedLabels(String targetId, String metricNames);

    /**
     * 查询label 值
     * @param req
     * @return
     */
    BaseResponse<Map<String, Set<String>>> queryLabelValues(QueryMetricLabelValuesReq req);

    /**
     * 生成告警规则查询ql
     * @param req
     * @return
     */
    MetricAlertPromQLRes genMetricAlertQl(MetricAlertRuleReq req);

    /**
     * 告警规则指标数据查询
     * @param req
     * @return
     */
    BaseResponse<QueryMetricDataResp> alertRuleQueryRange(QueryAlertRuleMetricDataReq req);
}
