package io.omnitracing.observation.observequeryservice.model.metric;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class MetricGroup {
    @JsonProperty("metric_group_id")
    private Long metricGroupId;

    @JsonProperty("metric_group_key")
    private String metricGroupKey;

    @JsonProperty("metric_group_alias")
    private String metricGroupAlias;

    @JsonProperty("metric_group_category")
    private String metricGroupCategory;

    @JsonProperty("metric_group_key_desc")
    private String metricGroupKeyDesc;

    private String source;

    @JsonProperty("target_id")
    private String targetId;

    private List<Metric> metrics;
    private List<MetricLabel> labels;

    @JsonProperty("metric_registry_desc")
    private String metricRegistryDesc;

    @JsonProperty("metric_label_desc")
    private String metricLabelDesc;
}
