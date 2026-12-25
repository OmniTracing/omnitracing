package io.omnitracing.alerthub.dto.operate;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.omnitracing.alerthub.OperateAuditTypeEnum;
import io.omnitracing.alerthub.async.event.OperateAuditEvent;
import lombok.Data;

/**
 * 静默了该故障
 * 标题：故障被静默，没有触发通知。详情：静默规则：{{.rule_name}}
 */
@Data
public class AuditSilence extends OperateAuditEvent {

    /**
     * 静默规则ID
     */
    @JsonProperty("silence_rule_id")
    private String silenceRuleId;

    /**
     * 静默规则名称
     */
    @JsonProperty("silence_rule_name")
    private String silenceRuleName;

    public static AuditSilence toSilenceEvent(String incidentId, Long ruleId, String ruleName) {
        AuditBaseInfo baseInfo = new AuditBaseInfo();
        baseInfo.setType(OperateAuditTypeEnum.I_M_SILENCE);
        baseInfo.setRefId(incidentId);

        AuditSilence event = new AuditSilence();
        event.setAuditBaseInfo(baseInfo);
        event.setSilenceRuleId(String.valueOf(ruleId));
        event.setSilenceRuleName(ruleName);

        return event;
    }

}
