package io.omnitracing.observation.observequeryservice.model.metric;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 指标时序查询响应的 dat 内层数据
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MetricSeriesData {

    @JsonProperty("metric_group_id")
    private Long metricGroupId;

    @JsonProperty("metric_id")
    private Long metricId;

    @JsonProperty("metric_alias")
    private String metricAlias;

    private Integer step;

    @JsonProperty("metric_series")
    private List<MetricSeries> metricSeries;
}
