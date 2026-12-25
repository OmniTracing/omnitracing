package io.omnitracing.alerthub.dto.operate;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.omnitracing.alerthub.OperateAuditTypeEnum;
import io.omnitracing.alerthub.async.event.OperateAuditEvent;
import lombok.Data;

/**
 * 屏蔽了该故障
 * 标题：屏蔽故障2小时/20分钟，期间不触发通知和升级
 */
@Data
public class AuditSnooze extends OperateAuditEvent {

    /**
     * 屏蔽分钟数
     */
    @JsonProperty("minutes")
    private Integer minutes;

    public static AuditSnooze toEvent(String uid, String incidentId, Integer minutes) {
        AuditBaseInfo baseInfo = new AuditBaseInfo();
        baseInfo.setType(OperateAuditTypeEnum.I_SNOOZE);
        baseInfo.setRefId(incidentId);
        baseInfo.setCreatorId(uid);
        baseInfo.setAccountId(uid);
        AuditSnooze event = new AuditSnooze();
        event.setMinutes(minutes);
        event.setAuditBaseInfo(baseInfo);
        return event;
    }


}
