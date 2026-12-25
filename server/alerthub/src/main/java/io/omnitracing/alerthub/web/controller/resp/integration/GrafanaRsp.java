package io.omnitracing.alerthub.web.controller.resp.integration;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.util.List;
import java.util.Map;

@Data
public class GrafanaRsp {

    @JsonProperty("panelId")
    private int panelId;

    @JsonProperty("dashboardId")
    private int dashboardId;

    @JsonProperty("ruleName")
    private String ruleName;

    @JsonProperty("state")
    private String state;

    @JsonProperty("ruleId")
    private int ruleId;

    @JsonProperty("title")
    private String title;

    @JsonProperty("ruleUrl")
    private String ruleUrl;

    @JsonProperty("orgId")
    private int orgId;

    @JsonProperty("evalMatches")
    private List<EvalMatchesItem> evalMatches;

    @JsonProperty("tags")
    private Tags tags;


    @Data
    public static class EvalMatchesItem {

        @JsonProperty("metric")
        private String metric;

        @JsonProperty("value")
        private int value;

        @JsonProperty("tags")
        private Map<String, Object> metricTags;
    }

    @Data
    public static class Tags {

        @JsonProperty("severity")
        private String severity;
    }

    @Data
    public static class MetricTags {

        @JsonProperty("severity")
        private String severity;

        @JsonProperty("channel_name")
        private String channelName;

        @JsonProperty("instance")
        private String instance;

        @JsonProperty("agent_id")
        private String agentId;

        @JsonProperty("master_host")
        private String masterHost;

        @JsonProperty("service_name")
        private String serviceName;

        @JsonProperty("node_name")
        private String nodeName;

        @JsonProperty("machine_id")
        private String machineId;

        @JsonProperty("agent_type")
        private String agentType;

        @JsonProperty("master_uuid")
        private String masterUuid;

        @JsonProperty("service_type")
        private String serviceType;

        @JsonProperty("node_type")
        private String nodeType;

        @JsonProperty("__name__")
        private String name;

        @JsonProperty("service_id")
        private String serviceId;

        @JsonProperty("job")
        private String job;

        @JsonProperty("node_id")
        private String nodeId;
    }
}
