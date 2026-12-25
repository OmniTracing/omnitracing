package io.omnitracing.observation.core.model.metric;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.util.List;

/**
 * @create 2025/11/20 16:09
 * @description TODO
 */
@Data
public class EventMetricInfo {
    @JsonProperty("describe")
    private String describe;

    @JsonProperty("main_metric")
    private Integer mainMetric;

    @JsonProperty("metric_registry_id")
    private Long metricRegistryId;

    @JsonProperty("metric_name")
    private String metricName;

    @JsonProperty("metric_ql")
    private String metricQl;

    @JsonProperty("metric_threshold_value")
    private List<MetricThresholdValue> metricThresholdValues;
}

