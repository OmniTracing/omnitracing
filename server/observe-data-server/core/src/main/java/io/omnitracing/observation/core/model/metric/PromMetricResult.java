package io.omnitracing.observation.core.model.metric;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;
import org.springframework.util.CollectionUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * @create 2025/10/21 17:27
 * @description TODO
 */
@Data
public class PromMetricResult {

    @JsonProperty("metric")
    private Map<String, String> metric;

    @JsonProperty("values")
    private List<List<Object>> values;

    @JsonProperty("value")
    private List<Object> value;

    public String getMetricSeriesName(){
        if (CollectionUtils.isEmpty(metric)) {
            return "";
        }
        List<String> labelNames = new ArrayList<>();
        metric.forEach((k, v) -> {
            labelNames.add(String.format("%s=%s", k, v));
        });
        return String.join(",", labelNames);
    }

}
