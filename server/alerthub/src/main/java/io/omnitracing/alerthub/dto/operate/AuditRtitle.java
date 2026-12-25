package io.omnitracing.alerthub.dto.operate;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.omnitracing.alerthub.async.event.OperateAuditEvent;
import lombok.Data;

/**
 * 标题：更新了故障标题，详情：
 */
@Data
public class AuditRtitle extends OperateAuditEvent {

    /**
     * 修改前标题
     */
    @JsonProperty("from")
    private String from;

    /**
     * 修改后标题
     */
    @JsonProperty("to")
    private String to;
}
