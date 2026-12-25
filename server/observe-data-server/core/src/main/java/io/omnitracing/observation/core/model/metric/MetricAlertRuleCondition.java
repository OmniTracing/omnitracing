package io.omnitracing.observation.core.model.metric;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.omnitracing.observation.core.common.enums.AlertRuleOperator;
import lombok.Data;

/**
 * @create 2025/11/19 16:35
 * @description TODO
 */
@Data
public class MetricAlertRuleCondition {
    @JsonProperty("metric_registry_id")
    private Long metricRegistryId;

    @JsonProperty("main_metric")
    private Integer mainMetric;

    @JsonProperty("rule_operator")
    private AlertRuleOperator ruleOperator;

    @JsonProperty("time_range")
    private String timeRange;

    @JsonProperty("time_range_unit")
    private String timeRangeUnit;

    @JsonProperty("trigger_value")
    private String triggerValue;

    @JsonProperty("unit")
    private String unit;

    /**
     * 指标ql
     */
    @JsonProperty("base_metric_ql")
    private String baseMetricQl;

    /**
     * 指标ql根据operator处理后的ql（比如环比等特殊operator需要额外处理）
     */
    @JsonProperty("operator_express_ql")
    private String operatorExpressQl;

    /**
     * 转化后携带具体触发条件的查询ql
     */
    @JsonProperty("alert_express_ql")
    private String alertExpressQl;

    @JsonProperty("metric_name")
    private String metricName;
}
