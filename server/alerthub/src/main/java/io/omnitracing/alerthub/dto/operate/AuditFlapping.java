package io.omnitracing.alerthub.dto.operate;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.omnitracing.alerthub.OperateAuditTypeEnum;
import io.omnitracing.alerthub.async.event.OperateAuditEvent;
import io.omnitracing.alerthub.cache.object.ActiveIncident;
import io.omnitracing.alerthub.cache.object.FlappingRuleConfig;
import lombok.Data;

/**
 * 系统抑制了该故障
 * 标题：故障状态变化频繁，将收敛通知{{.Flapping.MuteMinutes}}分钟，建议您优化告警策略。 收敛配置：{{.in_mins}}分钟内在，状态变化超过{{.max_changes}}次，屏蔽{{.mute_mins}}分钟
 */
@Data
public class AuditFlapping extends OperateAuditEvent {

    /**
     * 状态最大变化次数
     */
    @JsonProperty("max_changes")
    private Long maxChanges;

    /**
     * 单位时间，分钟
     */
    @JsonProperty("in_mins")
    private Long inMins;

    /**
     * 收敛时长，分钟
     */
    @JsonProperty("mute_mins")
    private Long muteMins;

    /**
     * 收敛结束时间, 秒时间戳
     */
    @JsonProperty("flapping_before")
    private Long flappingBefore;

    /**
     * 是否收敛(屏蔽通知), 触发抑制时为 true
     */
    @JsonProperty("converge")
    private boolean flappingConverge;

    public static AuditFlapping toFlappingIncidentEvent(ActiveIncident inc, FlappingRuleConfig config, Long flappingBefore) {
        AuditFlapping auditFlapping = new AuditFlapping();

        AuditBaseInfo baseInfo = new AuditBaseInfo();
        baseInfo.setType(OperateAuditTypeEnum.I_M_FLAPPING);
        baseInfo.setRefId(inc.getIncidentId());
        auditFlapping.setAuditBaseInfo(baseInfo);

        auditFlapping.setInMins(config.getInMinutes());
        auditFlapping.setMaxChanges(config.getMaxChanges());
        auditFlapping.setMuteMins(config.getMuteMinutes());
        auditFlapping.setFlappingBefore(flappingBefore);
        auditFlapping.setFlappingConverge(true);

        return auditFlapping;
    }

}
