package io.omnitracing.observation.core.model.metric;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.util.List;

/**
 * @create 2025/10/21 15:09
 * @description TODO
 */
@Data
public class PromMetricData {

    @JsonProperty("resultType")
    public String resultType;

    @JsonProperty("result")
    private List<PromMetricResult> result;

}
