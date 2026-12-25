package io.omnitracing.observation.datacollector.web.service;

import io.omnitracing.observation.datacollector.web.dto.report.PaasReportMetric;

import java.util.List;

/**
 * 指标数据上报
 * @create 2024/12/16 19:31
 */
public interface MetricReport {

    /**
     * 上报paas指标
     * @param metric
     */
    void reportPaasMetric(List<PaasReportMetric> metric);
}
