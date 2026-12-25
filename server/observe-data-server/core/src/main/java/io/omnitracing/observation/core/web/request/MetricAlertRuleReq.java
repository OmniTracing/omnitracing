package io.omnitracing.observation.core.web.request;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.omnitracing.observation.core.common.base.BaseExceptionCode;
import io.omnitracing.observation.core.common.base.BusinessException;
import io.omnitracing.observation.core.model.metric.LabelFilter;
import io.omnitracing.observation.core.model.metric.MetricAlertRuleCondition;
import lombok.Data;
import org.springframework.util.CollectionUtils;

import java.util.List;
import java.util.Objects;

/**
 * @create 2025/11/19 16:29
 * @description TODO
 */
@Data
public class MetricAlertRuleReq {
    @JsonProperty("metric_group_id")
    private Long metricGroupId;

    @JsonProperty("target_ids")
    private List<String> targetIds;

    @JsonProperty("metric_alert_rule_conditions")
    private List<MetricAlertRuleCondition> MetricAlertRuleConditions;

    @JsonProperty("label_filters")
    private List<LabelFilter> labelFilters;

    @JsonProperty("label_groups")
    private List<String> groups;

    public void verify(){
        if (Objects.isNull(this.getMetricGroupId())){
            throw new BusinessException(BaseExceptionCode.PARAM_ERROR.getCode(), "metric group id is null");
        }
        if (CollectionUtils.isEmpty(this.getMetricAlertRuleConditions())){
            throw new BusinessException(BaseExceptionCode.PARAM_ERROR.getCode(), "alert conditions is empty");
        }

        for (MetricAlertRuleCondition condition : this.getMetricAlertRuleConditions()) {
            if (Objects.isNull(condition.getMetricRegistryId())){
                throw new BusinessException(BaseExceptionCode.PARAM_ERROR.getCode(), "metric id is null");
            }
            if (Objects.isNull(condition.getRuleOperator())){
                throw new BusinessException(BaseExceptionCode.PARAM_ERROR.getCode(), "rule operator is null");
            }
            if (Objects.isNull(condition.getTriggerValue())){
                throw new BusinessException(BaseExceptionCode.PARAM_ERROR.getCode(), "trigger value is null");
            }
        }
    }
}
