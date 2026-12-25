package io.omnitracing.alerthub.dto.operate;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.omnitracing.alerthub.OperateAuditTypeEnum;
import io.omnitracing.alerthub.async.event.OperateAuditEvent;
import lombok.Data;

/**
 * 手动解决并关闭该故障
 * "标题：手动 | 关联告警自动恢复，系统自动关闭故障"
 */
@Data
public class AuditRslv extends OperateAuditEvent {

    /**
     * 动作来源
     * "enum": ["event", "autorslv", "console", "card", "wcard"],
     *  wcard - 企微卡片
     *  console - 控制台或 API
     *  autorslv - 超时系统自动恢复
     *  card - 消息卡片
     *  event - 事件上报
     */
    @JsonProperty("type")
    private String type;

    public static AuditRslv toAuditRslvEvent(String iid, String uid, String opType) {
        AuditRslv auditFlapping = new AuditRslv();

        AuditBaseInfo baseInfo = new AuditBaseInfo();
        baseInfo.setCreatorId(uid);
        baseInfo.setAccountId(uid);
        baseInfo.setType(OperateAuditTypeEnum.I_RSLV);
        baseInfo.setRefId(iid);
        auditFlapping.setAuditBaseInfo(baseInfo);

        auditFlapping.setType(opType);


        return auditFlapping;
    }

}
