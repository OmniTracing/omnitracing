package io.omnitracing.alerthub.dto.operate;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.omnitracing.alerthub.OperateAuditTypeEnum;
import io.omnitracing.alerthub.async.event.OperateAuditEvent;
import io.omnitracing.alerthub.cache.object.ActiveIncident;
import io.omnitracing.alerthub.cache.object.InhibitRuleConfig;
import lombok.Data;

/**
 * 抑制了该故障
 * 标题：故障被抑制，没有触发通知。详情：抑制规则{{.RuleID}}，源故障{{.SourceAlertID}}
 *
 * @create 2024/1/12 11:26
 */
@Data
public class AuditInhibit extends OperateAuditEvent {

    /**
     * 抑制规则ID
     */
    @JsonProperty( "inhibit_rule_id")
    private String inhibitRuleId;

    /**
     * 抑制规则名称
     */
    @JsonProperty( "inhibit_rule_name")
    private String inhibitRuleName;

    /**
     * 源故障ID
     */
    @JsonProperty( "source_incident_id")
    private String sourceIncidentId;

    /**
     * 源故障标题
     */
    @JsonProperty( "source_incident_title")
    private String sourceIncidentTitle;

    public static AuditInhibit toInhibitEvent(ActiveIncident targetInc, InhibitRuleConfig rule, ActiveIncident sourceInc) {
        AuditInhibit event = new AuditInhibit();

        AuditBaseInfo baseInfo = new AuditBaseInfo();
        baseInfo.setType(OperateAuditTypeEnum.I_M_INHIBIT);
        baseInfo.setRefId(targetInc.getIncidentId());
        event.setAuditBaseInfo(baseInfo);

        event.setInhibitRuleId(rule.getId() + "");
        event.setInhibitRuleName(rule.getRuleName());
        event.setSourceIncidentId(sourceInc.getIncidentId());
        event.setSourceIncidentTitle(sourceInc.getTitle());

        return event;
    }

}
