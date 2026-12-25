package io.omnitracing.alerthub.dto.n9e;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.util.List;

@Data
public class AlertRuleResponse {

    @JsonProperty("cluster")
    private String cluster;

    @JsonProperty("note")
    private String note;

    @JsonProperty("enable_days_of_week")
    private List<String> enableDaysOfWeek;

    @JsonProperty("notify_max_number")
    private int notifyMaxNumber;

    @JsonProperty("callbacks")
    private List<Object> callbacks;

    @JsonProperty("annotations")
    private Object annotations;

    @JsonProperty("datasource_ids")
    private List<Integer> datasourceIds;

    @JsonProperty("notify_channels")
    private List<Object> notifyChannels;

    @JsonProperty("prom_ql")
    private String promQl;

    @JsonProperty("append_tags")
    private List<String> appendTags;

    @JsonProperty("prom_for_duration")
    private int promForDuration;

    @JsonProperty("create_by")
    private String createBy;

    @JsonProperty("enable_stime")
    private String enableStime;

    @JsonProperty("disabled")
    private int disabled;

    @JsonProperty("recover_duration")
    private int recoverDuration;

    @JsonProperty("id")
    private int id;

    @JsonProperty("algo_params")
    private Object algoParams;

    @JsonProperty("update_by")
    private String updateBy;

    @JsonProperty("extra_config")
    private Object extraConfig;

    @JsonProperty("algorithm")
    private String algorithm;

    @JsonProperty("severity")
    private int severity;

    @JsonProperty("cate")
    private String cate;

    @JsonProperty("enable_etime")
    private String enableEtime;

    @JsonProperty("prod")
    private String prod;

    @JsonProperty("enable_etimes")
    private List<String> enableEtimes;

    @JsonProperty("prom_eval_interval")
    private int promEvalInterval;

    @JsonProperty("notify_repeat_step")
    private int notifyRepeatStep;

    @JsonProperty("biz_ext_json")
    private String bizExtJson;

    @JsonProperty("rule_config")
    private RuleConfig ruleConfig;

    @JsonProperty("enable_stimes")
    private List<String> enableStimes;

    @JsonProperty("notify_recovered")
    private int notifyRecovered;

    @JsonProperty("enable_in_bg")
    private int enableInBg;

    @JsonProperty("notify_groups_obj")
    private List<Object> notifyGroupsObj;

    @JsonProperty("delay")
    private int delay;

    @JsonProperty("group_id")
    private Long groupId;

    @JsonProperty("enable_days_of_weeks")
    private List<List<String>> enableDaysOfWeeks;

    @JsonProperty("runbook_url")
    private String runbookUrl;

    @JsonProperty("name")
    private String name;

    @JsonProperty("update_at")
    private int updateAt;

    @JsonProperty("create_at")
    private int createAt;

    @JsonProperty("notify_groups")
    private List<Object> notifyGroups;

    @JsonProperty("severities")
    private List<Integer> severities;

}
