package io.omnitracing.observation.core.web.request;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.util.List;

/**
 * @create 2025/10/21 10:24
 * @description TODO
 */
@Data
public class QueryMetricLabelValuesReq {

    @JsonProperty("target_id")
    private String targetId;

    @JsonProperty("metric_keys")
    private List<String> metricKeys;

    @JsonProperty("labels")
    private List<String> labels;

    @JsonProperty("start_time")
    private Long startTime;

    @JsonProperty("end_time")
    private Long endTime;

    @JsonProperty("namespace")
    private String namespace;
}
