package io.omnitracing.alerthub.dto.operate;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.omnitracing.alerthub.async.event.OperateAuditEvent;
import lombok.Data;

/**
 * 标题：将故障严重程度从{{.from}}更新为{{.to}}
 */
@Data
public class AuditRseverity extends OperateAuditEvent {

    /**
     * 修改前等级
     */
    @JsonProperty("from")
    private String from;

    /**
     * 修改后等级
     */
    @JsonProperty("to")
    private String to;
}
