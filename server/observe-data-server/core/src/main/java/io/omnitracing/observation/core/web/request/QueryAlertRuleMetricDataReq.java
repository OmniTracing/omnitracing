package io.omnitracing.observation.core.web.request;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import static io.omnitracing.observation.core.service.impl.QueryMetricDataServiceImpl.CHART_DEFAULT_STEP;

/**
 * @create 2025/11/21 11:47
 * @description TODO
 */
@Data
public class QueryAlertRuleMetricDataReq {
    /**
     * 数据点间隔,默认60
     */
    @JsonProperty("step")
    private Integer step = CHART_DEFAULT_STEP;

    /**
     * 查询开始时间,秒级时间戳
     */

    @JsonProperty("start_time")
    private Long startTime;

    /**
     * 查询结束时间,秒级时间戳
     */
    @JsonProperty("end_time")
    private Long endTime;

    /**
     * 是否包含主条件触发条件
     */
    @JsonProperty("include_main_condition")
    private Boolean includeMainCondition;

    /**
     * 是否包含其他指标条件
     */
    @JsonProperty("include_other_select")
    private Boolean includeOtherSelect;

    @JsonProperty("metric_alert_rule")
    private MetricAlertRuleReq metricAlertRule;

}
