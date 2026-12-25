package io.omnitracing.alerthub.dto.operate;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.omnitracing.alerthub.async.event.OperateAuditEvent;
import lombok.Data;

/**
 * 标题：发起评论   详情：{{.comment}}
 */
@Data
public class AuditSystemComment extends OperateAuditEvent {

    /**
     * 评论
     */
    @JsonProperty("comment")
    private String comment;
}
