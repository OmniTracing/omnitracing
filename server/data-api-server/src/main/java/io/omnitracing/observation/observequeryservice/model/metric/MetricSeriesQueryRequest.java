package io.omnitracing.observation.observequeryservice.model.metric;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * observe-data-serve 指标时序查询请求模型
 * 接口: POST /v1/api_server/query_range
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MetricSeriesQueryRequest {

    @JsonProperty("start_time")
    private Long startTime;

    @JsonProperty("end_time")
    private Long endTime;

    @JsonProperty("metric_group_id")
    private Long metricGroupId;

    @JsonProperty("metric_id")
    private Long metricId;

    private String namespace;

    private Integer step;

    @JsonProperty("group_by")
    private List<String> groupBy;

    @JsonProperty("label_filters")
    private List<LabelFilter> labelFilters;
}
