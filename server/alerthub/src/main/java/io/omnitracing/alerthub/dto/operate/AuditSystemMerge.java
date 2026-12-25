package io.omnitracing.alerthub.dto.operate;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.omnitracing.alerthub.async.event.OperateAuditEvent;
import lombok.Data;

import java.util.List;

/**
 * 标题：手动合并告警至故障{{.title}}         这个title可点击 跳转
 */
@Data
public class AuditSystemMerge extends OperateAuditEvent {

    /**
     * 被合并告警
     */
    @JsonProperty("source_alerts")
    private List<SourceAlerts> sourceAlerts;


    /**
     * 目标故障
     */
    @JsonProperty("target_incident")
    private TargetIncident targetIncident;

    /**
     * 评论
     */
    @JsonProperty("comment")
    private String comment;

    /**
     * 如有则展示。新的负责人
     */
    @JsonProperty("owner_id")
    private String ownerId;

    /**
     * 如有则展示。新的标题
     */
    @JsonProperty("title")
    private String title;

    /**
     * 被合并告警
     */
    @Data
    public static class SourceAlerts{

        /**
         * 告警ID
         */
        @JsonProperty("alert_id")
        private String alertId;

        /**
         * 标题
         */
        @JsonProperty("title")
        private String title;
    }


    /**
     * 目标故障
     */
    @Data
    public static class TargetIncident{

        /**
         * 故障ID
         */
        @JsonProperty("incident_id")
        private String incidentId;

        /**
         * 标题
         */
        @JsonProperty("title")
        private String title;

    }

}
