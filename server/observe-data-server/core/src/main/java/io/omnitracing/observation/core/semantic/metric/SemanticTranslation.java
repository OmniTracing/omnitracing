package io.omnitracing.observation.core.semantic.metric;

import io.omnitracing.observation.core.model.metric.LabelFilter;
import io.omnitracing.observation.core.model.metric.MetricAlertPromQLRes;
import io.omnitracing.observation.core.model.metric.MetricGroup;
import io.omnitracing.observation.core.web.request.MetricAlertRuleReq;

import java.util.List;

/**
 * @create 2025/10/13 15:44
 * @description metric 注册指标语义转换为查询ql
 */
public interface SemanticTranslation {

    /**
     * 注册指标转化为sql
     * @param metricGroup 指标组
     * @param metricId 指标id
     * @param labelFilters label过滤
     * @param interval 步长
     * @param groupBy 纬度对比
     * @param env 环境
     * @return promql
     */
    String translation(MetricGroup metricGroup, long metricId, List<LabelFilter> labelFilters, String interval, List<String> groupBy, String env);

    MetricAlertPromQLRes translationAlertRule(MetricGroup metricGroup, MetricAlertRuleReq req);
}