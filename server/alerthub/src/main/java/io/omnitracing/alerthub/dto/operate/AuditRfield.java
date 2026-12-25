package io.omnitracing.alerthub.dto.operate;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.omnitracing.alerthub.async.event.OperateAuditEvent;
import lombok.Data;

/**
 * 标题：将故障严重程度从{{.from}}更新为{{.to}}
 */
@Data
public class AuditRfield extends OperateAuditEvent {

    /**
     * 字段名称
     */
    @JsonProperty("field_name")
    private String fieldName;

    /**
     * 更新值
     */
    @JsonProperty("to")
    private String to;
}
