package io.omnitracing.observation.observequeryservice.model.metric;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class Metric {
    private Long id;

    @JsonProperty("metric_group_id")
    private Long metricGroupId;

    @JsonProperty("metric_key")
    private String metricKey;

    @JsonProperty("metric_type")
    private String metricType;

    @JsonProperty("metric_alias")
    private String metricAlias;

    private String unit;

    @JsonProperty("data_type")
    private String dataType;

    @JsonProperty("compute_type")
    private String computeType;

    @JsonProperty("group_type")
    private String groupType;

    @JsonProperty("sub_query_metrics")
    private List<SubQueryMetric> subQueryMetrics;

    @JsonProperty("composite_metric_expression")
    private String compositeMetricExpression;

    private String source;
    private Integer display;

    @JsonProperty("CreateAt")
    private String createAt;

    @JsonProperty("create_by")
    private String createBy;

    @JsonProperty("update_at")
    private String updateAt;

    @JsonProperty("update_by")
    private String updateBy;
}
