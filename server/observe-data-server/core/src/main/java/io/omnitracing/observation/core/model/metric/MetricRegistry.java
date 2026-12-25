package io.omnitracing.observation.core.model.metric;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.omnitracing.observation.core.common.enums.metric.MetricComputeType;
import io.omnitracing.observation.core.common.enums.metric.MetricDataType;
import io.omnitracing.observation.core.common.enums.metric.MetricGroupType;
import io.omnitracing.observation.core.common.enums.metric.MetricType;
import io.omnitracing.observation.core.common.enums.SourceType;
import io.omnitracing.observation.core.model.BaseModel;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.HashSet;
import java.util.Set;


/**
 * @create 2025/10/13 15:52
 * @description TODO
 */
@EqualsAndHashCode(callSuper = true)
@Data
@JsonInclude(JsonInclude.Include.NON_NULL)
@TableName("metric_registry")
public class MetricRegistry extends BaseModel {

    @JsonProperty("metric_group_id")
    private Long metricGroupId;

    @JsonProperty("metric_key")
    private String metricKey;

    @JsonProperty("metric_type")
    private MetricType metricType;

    @JsonProperty("metric_alias")
    private String metricAlias;

    @JsonProperty("unit")
    private String unit;

    @JsonProperty("data_type")
    private MetricDataType dataType;

    @JsonProperty("compute_type")
    private MetricComputeType computeType;

    @JsonProperty("quantile_value")
    private Double quantileValue;

    @JsonProperty("group_type")
    private MetricGroupType groupType;

    @JsonProperty("sub_query_metrics")
    private String subQueryMetrics;

    @JsonProperty("composite_metric_expression")
    private String compositeMetricExpression;

    @JsonProperty("source")
    @TableField("metric_registry_source")
    private SourceType source;

    @TableField(exist = false)
    private Set<String> labelKey = new HashSet<>();
}
