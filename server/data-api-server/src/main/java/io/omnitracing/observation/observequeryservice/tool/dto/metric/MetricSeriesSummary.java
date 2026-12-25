package io.omnitracing.observation.observequeryservice.tool.dto.metric;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 结构化指标时序分析摘要
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MetricSeriesSummary {

    private String metricName;
    private String metricAlias;
    private String unit;
    private String serviceName;
    private String namespace;

    private double min;
    private double max;
    private double avg;
    private double current;
    private String trend; // STABLE, INCREASING, DECREASING, SPIKE

    /**
     * 降采样后的关键时序点（最多 10-15 点），控制 Token 预算
     */
    private List<SampledPoint> sampledPoints;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SampledPoint {
        private String time;
        private double value;
    }
}
