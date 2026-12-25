package io.omnitracing.alerthub.dto.operate;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.omnitracing.alerthub.OperateAuditTypeEnum;
import io.omnitracing.alerthub.async.event.OperateAuditEvent;
import io.omnitracing.alerthub.web.controller.resp.IncidentInfoVO;
import lombok.Data;
import lombok.experimental.Accessors;

import java.util.List;
import java.util.Set;

/**
 * 重新分派了处理人员
 * 标题：将故障指派(assign)/升级(escalate)/重新指派(reassign/reopen)给{{.to}} ，分派策略：xx，环节yy
 */
@Data
@Accessors(chain = true)
public class AuditAssign extends OperateAuditEvent {

    /**
     * 分派
     */
    public static final String ASSIGN = "assign";

    /**
     * 重新分派
     */
    public static final String REASSIGN = "reassign";

    /**
     * 升级分派
     */
    public static final String ESCALATE = "escalate";

    /**
     * 分派环节，第几个环节
     */
    @JsonProperty("layerIdx")
    private int layerIdx;

    /**
     * 分派策略名称
     */
    @JsonProperty("escalateRuleName")
    private String escalateRuleName;

    /**
     * 分派策略id
     */
    @JsonProperty("escalateRuleId")
    private Long escalateRuleId;

    /**
     * 最终分派人员ID列表
     */
    @JsonProperty("to")
    private Set<String> to;

    /**
     * type为 assign（分派）、reopen、reassign（重新分派）、escalate（升级分派）
     */
    @JsonProperty("type")
    private String type;

    public static AuditAssign toAuditAssign(String iid, Set<String> newHandleUsers, String type, String userName) {
        AuditAssign auditNew = new AuditAssign();
        auditNew.setTo(newHandleUsers);
        auditNew.setType(type);
        auditNew.setAuditBaseInfo(new AuditBaseInfo()
                .setRefId(iid)
                .setType(OperateAuditTypeEnum.I_ASSIGN)
                .setCreatorId(userName)
                .setAccountId(userName)
        );
        return auditNew;
    }

}
