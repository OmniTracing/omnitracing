package io.omnitracing.observation.observequeryservice.model.metric;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MetricResult {

    private String status;
    private MetricData data;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MetricData {
        private String resultType;
        private List<MetricSeries> result;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MetricSeries {
        private Map<String, String> metric;
        private List<List<Object>> values;
    }
}
