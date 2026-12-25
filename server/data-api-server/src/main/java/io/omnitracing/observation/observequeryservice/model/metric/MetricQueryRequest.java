package io.omnitracing.observation.observequeryservice.model.metric;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MetricQueryRequest {

    private String query;
    private Long start;
    private Long end;
    private Integer step;
}
