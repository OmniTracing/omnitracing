package io.omnitracing.observation.observequeryservice.model.metric;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class MetricGroupData {
    private List<MetricGroup> list;
    private Integer total;
}
