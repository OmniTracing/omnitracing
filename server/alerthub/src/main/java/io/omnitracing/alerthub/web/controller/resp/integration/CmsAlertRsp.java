package io.omnitracing.alerthub.web.controller.resp.integration;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.util.Date;
import java.util.List;

@Data
public class CmsAlertRsp {

    @JsonProperty("recoverTime")
    private String recoverTime;

    @JsonProperty("alarmStatus")
    private int alarmStatus;

    @JsonProperty("alarmType")
    private String alarmType;

    @JsonFormat(locale = "zh", timezone = "GMT+8", pattern = "yyyy-MM-dd HH:mm:ss")
    @JsonProperty("firstOccurTime")
    private Date firstOccurTime;

    @JsonProperty("durationTime")
    private int durationTime;

    @JsonProperty("sessionId")
    private String sessionId;

    @JsonProperty("alarmObjInfo")
    private AlarmObjInfo alarmObjInfo;

    @JsonProperty("alarmPolicyInfo")
    private AlarmPolicyInfo alarmPolicyInfo;

    @JsonProperty("content")
    private String content;

    @Data
    public static class AlarmObjInfo {

        @JsonProperty("region")
        private String region;

        @JsonProperty("namespace")
        private String namespace;

        @JsonProperty("appId")
        private String appId;

        @JsonProperty("uin")
        private String uin;

        @JsonProperty("index_name")
        private String indexName;

        @JsonProperty("dimensions")
        private DimensionsInfo dimensionsInfo;
    }

    @Data
    public static class AlarmPolicyInfo {

        @JsonProperty("policyId")
        private String policyId;

        @JsonProperty("policyName")
        private String policyName;

        @JsonProperty("policyType")
        private String policyType;

        @JsonProperty("cycleId")
        private String cycleId;

        @JsonProperty("conditions")
        private List<ConditionsItem> conditions;

        @JsonProperty("panelUrl")
        private String panelUrl;
    }

    @Data
    public static class ConditionsItem {

        @JsonProperty("agg")
        private String agg;

        @JsonProperty("period")
        private String period;

        @JsonProperty("metricName")
        private String metricName;

        @JsonProperty("metricAlias")
        private String metricAlias;

        @JsonProperty("calcType")
        private String calcType;

        @JsonProperty("currentValue")
        private String currentValue;

        @JsonProperty("calcValue")
        private String calcValue;
    }

    @Data
    public static class DimensionsInfo {
        @JsonProperty("unInstanceId")
        private String unInstanceId;

        @JsonProperty("objId")
        private String objId;
    }
}
