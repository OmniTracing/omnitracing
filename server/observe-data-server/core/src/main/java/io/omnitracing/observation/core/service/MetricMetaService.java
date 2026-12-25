package io.omnitracing.observation.core.service;

import io.omnitracing.observation.core.model.metric.MetricGroup;
import io.omnitracing.observation.core.model.metric.MetricRegistry;

/**
 * @create 2025/10/14 15:22
 * @description 指标元数据服务，提供查询上游指标元数据接口
 */
public interface MetricMetaService {

    MetricGroup getMetricGroupById(long groupId);

    MetricRegistry getMetricRegistryById(long metricId);

}
