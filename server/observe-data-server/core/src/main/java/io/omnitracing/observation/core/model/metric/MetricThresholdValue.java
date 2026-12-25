package io.omnitracing.observation.core.model.metric;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * @create 2025/11/20 16:22
 * @description TODO
 */
@Data
@AllArgsConstructor
public class MetricThresholdValue {

    @JsonProperty("operator")
    private String operator;

    @JsonProperty("value")
    private String value;

}
