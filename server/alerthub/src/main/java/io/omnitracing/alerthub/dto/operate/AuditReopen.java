package io.omnitracing.alerthub.dto.operate;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.omnitracing.alerthub.async.event.OperateAuditEvent;
import lombok.Data;

/**
 * 重新打开故障
 * 标题：重新打开故障，详情：
 */
@Data
public class AuditReopen extends OperateAuditEvent {

    /**
     * 原因
     */
    @JsonProperty("reason")
    private String reason;
}
