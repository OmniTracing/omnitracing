package io.omnitracing.alerthub.dto.n9e;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.util.List;

/**
 * @create 2024/7/4 17:36
 */
@Data
public class AlertRuleAddReq {

    @JsonProperty("group_id")
    private Long groupId;

    @JsonProperty("note")
    private String note;

    @JsonProperty("prod")
    private String prod;

    @JsonProperty("enable_etimes")
    private List<String> enableEtimes;

    @JsonProperty("prom_eval_interval")
    private int promEvalInterval;

    @JsonProperty("rule_config")
    private RuleConfig ruleConfig;

    @JsonProperty("callbacks")
    private List<Object> callbacks;

//    @JsonProperty("datasource_ids")
//    private List<Object> datasourceIds;

    @JsonProperty("append_tags")
    private List<String> appendTags;

    @JsonProperty("enable_stimes")
    private List<String> enableStimes;

    @JsonProperty("notify_recovered")
    private int notifyRecovered;

    @JsonProperty("enable_in_bg")
    private int enableInBg;

    @JsonProperty("prom_for_duration")
    private int promForDuration;

    @JsonProperty("enable_status")
    private boolean enableStatus;

    @JsonProperty("enable_days_of_weeks")
    private List<List<String>> enableDaysOfWeeks;

    @JsonProperty("name")
    private String name;

    @JsonProperty("disabled")
    private int disabled;

    @Data
    public static class Keys {

        @JsonProperty("labelKey")
        private String labelKey;

        @JsonProperty("valueKey")
        private String valueKey;
    }

}
