package io.omnitracing.observation.core.model.metric;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.util.List;

/**
 * @create 2025/11/20 16:31
 * @description TODO
 */
@Data
public class MetricAlertPromQLRes {

    @JsonProperty("whole_alert_ql")
    private String wholeAlertQl;

    @JsonProperty("metric_alert_rule_conditions")
    private List<MetricAlertRuleCondition> metricAlertRuleConditions;
}
