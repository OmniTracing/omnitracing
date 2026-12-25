package io.omnitracing.alerthub.dto.operate;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.omnitracing.alerthub.OperateAuditTypeEnum;
import io.omnitracing.alerthub.async.event.OperateAuditEvent;
import io.omnitracing.alerthub.cache.object.ActiveIncident;
import lombok.Data;

/**
 * 触发风暴预警
 * 标题：聚合告警达到{{.threshold}}条，触发风暴预警
 */
@Data
public class AuditStorm extends OperateAuditEvent {

    /**
     * 分派环节，第几个环节，默认0，js会+1
     */
    @JsonProperty("threshold")
    private Long threshold;

    public static AuditStorm toStormAlarm(ActiveIncident inc, Long threshold) {
        AuditStorm auditStorm = new AuditStorm();

        AuditBaseInfo baseInfo = new AuditBaseInfo();
        baseInfo.setType(OperateAuditTypeEnum.I_STORM);
        baseInfo.setRefId(inc.getIncidentId());
        auditStorm.setAuditBaseInfo(baseInfo);

        auditStorm.setThreshold(threshold);

        return auditStorm;
    }

}
