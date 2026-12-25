package io.omnitracing.observation.core.web.controller;

import io.omnitracing.observation.core.common.base.BaseResponse;
import io.omnitracing.observation.core.model.metric.MetricAlertPromQLRes;
import io.omnitracing.observation.core.service.QueryMetricDataService;
import io.omnitracing.observation.core.web.request.MetricAlertRuleReq;
import io.omnitracing.observation.core.web.request.QueryAlertRuleMetricDataReq;
import io.omnitracing.observation.core.web.request.QueryMetricDataReq;
import io.omnitracing.observation.core.web.request.QueryMetricLabelValuesReq;
import io.omnitracing.observation.core.web.response.QueryMetricDataResp;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * @create 2025/10/16 19:21
 * @description TODO
 */
@RestController
@RequestMapping("/v1/api_server")
public class QueryMetricDataController {

    @Autowired
    private QueryMetricDataService queryMetricDataService;

    @PostMapping("/query_metric_data")
    public BaseResponse<QueryMetricDataResp> queryMetricData(@RequestBody QueryMetricDataReq req) {
        return queryMetricDataService.queryMetricData(req);
    }

    @PostMapping("/gen_metric_prom_ql")
    public BaseResponse<String> genMetricPromQl(@RequestBody QueryMetricDataReq req){
        return queryMetricDataService.genMetricPromQl(req);
    }

    @PostMapping("/query_metric_data_point")
    public BaseResponse<QueryMetricDataResp> queryMetricDataPoint(@RequestBody QueryMetricDataReq req) {
        return queryMetricDataService.queryMetricSingleData(req);
    }

    @GetMapping("/query_range")
    public BaseResponse<QueryMetricDataResp> queryRange(@RequestParam("ql") String ql,
                                                        @RequestParam("start_time")Long startTime,
                                                        @RequestParam("end_time")Long endTime,
                                                        @RequestParam("step")Integer step){
        return queryMetricDataService.queryMetricData(ql, startTime, endTime, step);
    }

    @GetMapping("/query")
    public BaseResponse<QueryMetricDataResp> query(@RequestParam("ql")String ql,
                                                   @RequestParam(value = "time", required = false)Long time){
        return queryMetricDataService.queryMetricSingleData(ql, time);
    }

    @GetMapping("/reported_metric")
    public BaseResponse<List<String>> getReportedMetric(@RequestParam(value = "target_id", required = false) String targetId,
                                                      @RequestParam("source")String source){
        return queryMetricDataService.getReportedMetric(targetId, source);
    }

    @GetMapping("/reported_label")
    public BaseResponse<Map<String, List<String>>> getReportedLabels(@RequestParam(value = "target_id", required = false) String targetId,
                                                        @RequestParam("metric_keys")String metricKeys){
        return queryMetricDataService.getReportedLabels(targetId, metricKeys);
    }

    @PostMapping("/label_values")
    public BaseResponse<Map<String, Set<String>>> getLabelValues(@RequestBody QueryMetricLabelValuesReq req){
        return queryMetricDataService.queryLabelValues(req);
    }

    @PostMapping("/gen_alert_ql")
    public BaseResponse<MetricAlertPromQLRes> genAlertQl(@RequestBody MetricAlertRuleReq req){
        return BaseResponse.build(queryMetricDataService.genMetricAlertQl(req));
    }

    @PostMapping("/alert_rule_query_range")
    public BaseResponse<QueryMetricDataResp> alertRuleQueryRange(@RequestBody QueryAlertRuleMetricDataReq req){
        return queryMetricDataService.alertRuleQueryRange(req);
    }
}
