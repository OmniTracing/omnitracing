package io.omnitracing.observation.observequeryservice.model.metric;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 单条指标时序数据
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MetricSeries {

    @JsonProperty("series_name")
    private String seriesName;

    @JsonProperty("time_stamp")
    private List<Long> timeStamp;

    private List<Double> values;
}
