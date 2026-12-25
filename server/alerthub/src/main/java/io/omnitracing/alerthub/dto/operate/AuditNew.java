package io.omnitracing.alerthub.dto.operate;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.omnitracing.alerthub.OperateAuditTypeEnum;
import io.omnitracing.alerthub.async.event.OperateAuditEvent;
import io.omnitracing.alerthub.cache.object.ActiveIncident;
import lombok.Data;

/**
 * 分派
 * 标题：触发新故障 | 手动创建新故障 详情：严重程度，故障标题
 */
@Data
public class AuditNew extends OperateAuditEvent {

    /**
     * 严重程度,如 Warning、Critical、Info
     */
    @JsonProperty( "severity")
    private String severity;

    /**
     * 故障标题
     */
    @JsonProperty( "title")
    private String title;

    public static AuditNew toAuditNew(ActiveIncident incident) {
        AuditNew auditNew = new AuditNew();
        auditNew.setTitle(String.format("触发新故障 %s", incident.getTitle()));
        auditNew.setSeverity(incident.getSeverity());
        auditNew.setAuditBaseInfo(new AuditBaseInfo()
                .setRefId(incident.getIncidentId())
                .setType(OperateAuditTypeEnum.I_NEW)
        );
        return auditNew;
    }
}
