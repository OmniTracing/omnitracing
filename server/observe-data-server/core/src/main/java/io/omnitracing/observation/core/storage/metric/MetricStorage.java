package io.omnitracing.observation.core.storage.metric;

import io.omnitracing.observation.core.model.metric.DataPoint;
import io.omnitracing.observation.core.web.request.QueryMetricLabelValuesReq;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * @create 2025/10/13 15:24
 * @description 指标存储层，提供查询底层数据源数据接口
 */
public interface MetricStorage {

    /**
     * 查询指标时序数据
     * @param query 查询语句
     * @param startTime 开始时间
     * @param endTime 结束时间
     * @param step 查询步长
     * @return 返回Map<聚合纬度,数据点list>
     */
    Map<String, List<DataPoint>> query(String query, Long startTime, Long endTime, Integer step);

    /**
     * 查询单个指数据点
     * @param query 查询语句
     * @param time 时间点 可为空，为空获取当前最新数据点
     * @return
     */
    Map<String, List<DataPoint>> getSingleDataPoint(String query, Long time);

    /**
     * 指标查询, 按targetID纬度来查询
     * @param targetId targetId
     * @param targetType targetType
     * @param source 来源
     * @return 指标名数组
     */
    List<String> queryMetricName(String targetId, String targetType, String source);

    /**
     * 纬度查询, 按targetID和metric来查
     * @param targetId targetId
     * @param targetType targetType
     * @param metricNames 指标名数组
     * @return label数组
     */
    List<String> queryMetricLabels(String targetId, String targetType, List<String> metricNames);

    /**
     * 纬度值查询，按targetID、metric、label来查询纬度值
     * @param req 查询请求
     * @param targetType targetType
     * @return <LABEL,SET<VALUES>>
     */
    Map<String, Set<String>> queryLabelValues(QueryMetricLabelValuesReq req, String targetType);
}
