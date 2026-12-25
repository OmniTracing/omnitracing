package io.omnitracing.observation.core.service;

import io.omnitracing.observation.core.model.metric.DataPoint;
import io.omnitracing.observation.core.web.request.QueryMetricDataReq;

import java.util.List;
import java.util.Map;

/**
 * @create 2025/10/30 17:04
 * @description TODO
 */
@FunctionalInterface
public interface MetricQueryFunction {
    Map<String, List<DataPoint>> query(String ql, QueryMetricDataReq req, Integer step);
}
