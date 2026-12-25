package io.omnitracing.observation.observequeryservice.model.metric;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SubQueryMetric {
    @JsonProperty("metric_alias")
    private String metricAlias;

    @JsonProperty("metric_id")
    private Long metricId;

    @JsonProperty("label_filters")
    private List<LabelFilter> labelFilters;
}
