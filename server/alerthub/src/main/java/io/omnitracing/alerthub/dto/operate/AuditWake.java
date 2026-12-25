package io.omnitracing.alerthub.dto.operate;

import io.omnitracing.alerthub.OperateAuditTypeEnum;
import io.omnitracing.alerthub.async.event.OperateAuditEvent;
import lombok.Data;

/**
 * 屏蔽了该故障
 * 标题：屏蔽故障2小时/20分钟，期间不触发通知和升级
 */
@Data
public class AuditWake extends OperateAuditEvent {

    public static AuditWake toEvent(String uid, String incidentId) {
        AuditBaseInfo baseInfo = new AuditBaseInfo();
        baseInfo.setType(OperateAuditTypeEnum.I_WAKE);
        baseInfo.setRefId(incidentId);
        baseInfo.setCreatorId(uid);
        baseInfo.setAccountId(uid);
        AuditWake event = new AuditWake();
        event.setAuditBaseInfo(baseInfo);
        return event;
    }


}
