package io.omnitracing.alerthub.dto.operate;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.omnitracing.alerthub.OperateAuditTypeEnum;
import io.omnitracing.alerthub.async.event.OperateAuditEvent;
import io.omnitracing.alerthub.cache.object.ActiveIncident;
import lombok.Data;

/**
 * 标题：收到新的告警事件，系统自动触发告警，等级为{{.severity}}
 */
@Data
public class AuditSystemNew extends OperateAuditEvent {

    /**
     * 等级
     */
    @JsonProperty("severity")
    private String severity;

    /**
     * 状态
     */
    @JsonProperty("status")
    private String status;

    public static AuditSystemNew toAuditNew(ActiveIncident incident) {
        AuditSystemNew auditNew = new AuditSystemNew();
        auditNew.setStatus(incident.getStatus());
        auditNew.setSeverity(incident.getSeverity());
        auditNew.setAuditBaseInfo(new AuditBaseInfo()
                .setRefId(incident.getIncidentId())
                .setType(OperateAuditTypeEnum.A_NEW)
        );
        return auditNew;
    }
}
