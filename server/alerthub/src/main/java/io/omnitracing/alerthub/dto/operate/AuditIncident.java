package io.omnitracing.alerthub.dto.operate;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.omnitracing.alerthub.async.event.OperateAuditEvent;
import lombok.Data;

import java.util.List;

/**
 * 合并故障
 * source标题：手动合并故障至{{.target_incident.title}}  title可跳转   target标题：手动将{{.source_incidents.titles}}等故障合并至当前故障     详情：{{.comment}}"
 * @create 2024/1/11 17:27
 */
@Data
public class AuditIncident extends OperateAuditEvent {


    /**
     * 被合并故障
     */
    @JsonProperty("source_incidents")
    private List<AuditSourceIncident> sourceIncidents;

    /**
     * 目标故障
     */
    @JsonProperty("target_incident")
    private AuditSourceIncident targetIncident;

    /**
     * 评论
     */
    @JsonProperty("comment")
    private String comment;

    /**
     * 新title
     */
    @JsonProperty("title")
    private String title;

    public static class AuditSourceIncident {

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
