package io.omnitracing.alerthub.dto.operate;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.omnitracing.alerthub.async.event.OperateAuditEvent;
import lombok.Data;

@Data
public class AuditCustom extends OperateAuditEvent {

    /**
     * 自定义操作集成ID
     */
    @JsonProperty("integration_id")
    private String integrationId;

}
