package io.omnitracing.observation.observequeryservice.tool.dto.metric;

import io.omnitracing.observation.observequeryservice.model.metric.MetricGroup;
import io.omnitracing.observation.observequeryservice.model.metric.MetricGroupCategory;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

/**
 * 分类指标元数据结果
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CategorizedMetricsResult {

    /**
     * 查询时传入的微服务名称，可为空
     */
    private String serviceName;

    /**
     * 按分类划分的指标组映射
     */
    private Map<MetricGroupCategory, List<MetricGroup>> categorizedGroups;

    /**
     * 系统指标总数
     */
    private int totalSystemMetrics;

    /**
     * 该服务自定义指标总数
     */
    private int totalCustomMetrics;
}
