package io.omnitracing.observation.core.web.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.util.List;

/**
 * @create 2025/10/17 10:14
 * @description TODO
 */
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
public class QueryMetricDataResp {

    @JsonProperty("metric_group_id")
    private Long metricGroupId;

    @JsonProperty("metric_id")
    private Long metricId;

    @JsonProperty("metric_alias")
    private String metricAlias;

    @JsonProperty("start_time")
    private Long startTime;

    @JsonProperty("end_time")
    private Long endTime;

    @JsonProperty("step")
    private Integer step;

    @JsonProperty("metric_series")
    private List<MetricSeriesDto> metricSeries;
}
