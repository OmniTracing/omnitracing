package io.omnitracing.observation.core.model.metric;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.util.List;

/**
 * @create 2025/10/15 20:25
 * @description TODO
 */
@Data
public class SubQueryMetric {

    @JsonProperty("metric_alias")
    private String metricAlias;

    @JsonProperty("metric_id")
    private Long metricId;

    @JsonProperty("label_filters")
    private List<LabelFilter> labelFilters;
}
