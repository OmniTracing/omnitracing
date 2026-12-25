package io.omnitracing.alerthub.web.controller.req;

import java.util.HashMap;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

@Data
public class N9eAlertRsp {

    @JsonProperty("cluster")
    private String cluster;

    @JsonProperty("callbacks")
    private List<Object> callbacks;

    @JsonProperty("annotations")
    private Annotations annotations;

    @JsonProperty("notify_channels")
    private List<String> notifyChannels;

    @JsonProperty("prom_ql")
    private String promQl;

    @JsonProperty("last_eval_time")
    private long lastEvalTime;

    @JsonProperty("prom_for_duration")
    private long promForDuration;

    @JsonProperty("trigger_time")
    private long triggerTime;

    @JsonProperty("id")
    private long id;

    @JsonProperty("target_note")
    private String targetNote;

    @JsonProperty("extra_config")
    private ExtraConfig extraConfig;

    @JsonProperty("claimant")
    private String claimant;

    @JsonProperty("rule_note")
    private String ruleNote;

    @JsonProperty("last_escalation_notify_time")
    private long lastEscalationNotifyTime;

    @JsonProperty("severity")
    private int severity;

    @JsonProperty("last_sent_time")
    private long lastSentTime;

    @JsonProperty("cate")
    private String cate;

    @JsonProperty("datasource_id")
    private long datasourceId;

    @JsonProperty("target_ident")
    private String targetIdent;

    @JsonProperty("sub_rule_id")
    private long subRuleId;

    @JsonProperty("prom_eval_interval")
    private long promEvalInterval;

    @JsonProperty("group_name")
    private String groupName;

    @JsonProperty("rule_name")
    private String ruleName;

    @JsonProperty("is_recovered")
    private boolean isRecovered;

    @JsonProperty("rule_config")
    private RuleConfig ruleConfig;

    @JsonProperty("trigger_value")
    private String triggerValue;

    @JsonProperty("notify_recovered")
    private long notifyRecovered;

    @JsonProperty("notify_groups_obj")
    private List<NotifyGroupsObjItem> notifyGroupsObj;

    @JsonProperty("tags")
    private List<String> tags;

    @JsonProperty("rule_id")
    private long ruleId;

    @JsonProperty("notify_users")
    private List<String> notifyUsers;

    @JsonProperty("group_id")
    private long groupId;

    @JsonProperty("first_trigger_time")
    private long firstTriggerTime;

    @JsonProperty("rule_prod")
    private String ruleProd;

    @JsonProperty("notify_cur_number")
    private long notifyCurNumber;

    @JsonProperty("hash")
    private String hash;

    @JsonProperty("notify_groups")
    private List<String> notifyGroups;

    @JsonProperty("tags_map")
    private HashMap<String, String> tagsMap;

    @JsonProperty("notify_template_id")
    private long notifyTemplateId;

    @JsonProperty("notify_transform_rule")
    private String notifyTransformRule;

    @JsonProperty("event_metric_info")
    private List<EventMetricInfo> eventMetricInfo;

    @JsonProperty("event_begin_time")
    private Long eventBeginTime;

    /**
     * 是否允许使用分派策略
     */
    @JsonProperty("enable_dispatch_strategy")
    private boolean enableDispatchStrategy;

    public static class Annotations {

    }

    @Data
    public static class NotifyUsersObjItem {

        @JsonProperty("roles")
        private List<String> roles;

        @JsonProperty("admin")
        private boolean admin;

        @JsonProperty("portrait")
        private String portrait;

        @JsonProperty("maintainer")
        private long maintainer;

        @JsonProperty("create_by")
        private String createBy;

        @JsonProperty("phone")
        private String phone;

        @JsonProperty("nickname")
        private String nickname;

        @JsonProperty("update_at")
        private long updateAt;

        @JsonProperty("id")
        private long id;

        @JsonProperty("create_at")
        private long createAt;

        @JsonProperty("update_by")
        private String updateBy;

        @JsonProperty("email")
        private String email;

        @JsonProperty("contacts")
        private Contacts contacts;

        @JsonProperty("username")
        private String username;
    }

    @Data
    public static class NotifyGroupsObjItem {

        @JsonProperty("create_by")
        private String createBy;

        @JsonProperty("note")
        private String note;

        @JsonProperty("name")
        private String name;

        @JsonProperty("update_at")
        private long updateAt;

        @JsonProperty("id")
        private long id;

        @JsonProperty("create_at")
        private long createAt;

        @JsonProperty("update_by")
        private String updateBy;
    }

    public static class ExtraConfig {

    }


    @Data
    public static class RuleConfig {

        @JsonProperty("queries")
        private List<QueriesItem> queries;

        @Data
        public static class QueriesItem {

            @JsonProperty("severity")
            private long severity;

            @JsonProperty("keys")
            private Keys keys;

            @JsonProperty("prom_ql")
            private String promQl;

        }

        @Data
        public static class Keys {

            @JsonProperty("labelKey")
            private String labelKey;

            @JsonProperty("valueKey")
            private String valueKey;
        }

    }

	@Data
	public static class Contacts{

		@JsonProperty("dingtalk_robot_token")
		private String dingtalkRobotToken;
	}

    @Data
    public static class EventMetricInfo{
        @JsonProperty("metric_name")
        private String metricName;

        @JsonProperty("metric_ql")
        private String metricQl;

        @JsonProperty("describe")
        private String describe;

        @JsonProperty("metric_threshold_value")
        private MetricThresholdValue[] metricThresholdValue;

        @JsonProperty("main_metric")
        private Integer mainMetric;

        @JsonProperty("unit")
        private String unit;

        // 只有主指标条件才会有值
        @JsonProperty("value")
        private String value;
    }

    @Data
    public static class MetricThresholdValue{
        private String operator;

        private String value;
    }

}
