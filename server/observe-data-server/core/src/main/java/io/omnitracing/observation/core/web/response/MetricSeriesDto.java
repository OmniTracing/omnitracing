package io.omnitracing.observation.core.web.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.util.List;

/**
 * @create 2025/10/21 17:15
 * @description 指标时许数据
 */
@Data
public class MetricSeriesDto {

    @JsonProperty("series_name")
    private String seriesName;

    @JsonProperty("time_stamp")
    private List<Long> timeStamp;

    @JsonProperty("values")
    private List<Double> values;
}
