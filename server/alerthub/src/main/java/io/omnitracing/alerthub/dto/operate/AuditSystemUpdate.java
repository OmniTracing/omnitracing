package io.omnitracing.alerthub.dto.operate;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.omnitracing.alerthub.async.event.OperateAuditEvent;
import lombok.Data;

/**
 * 标题：收到新的告警事件，系统自动更新了告警，等级为{{.severity}}，状态为{{.status}}，{{if .progress=Triggered}}并重新打开/{{if .progress=Closed}}自动关闭告警
 */
@Data
public class AuditSystemUpdate extends OperateAuditEvent {

    /**
     * 等级
     */
    @JsonProperty("severity")
    private String severity;

    /**
     * 状态
     */
    @JsonProperty("status")
    private String status;

    /**
     * 仅当变更时返回
     */
    @JsonProperty("progress")
    private String progress;
}
