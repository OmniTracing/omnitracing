package io.omnitracing.alerthub.dto.operate;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.omnitracing.alerthub.async.event.OperateAuditEvent;
import lombok.Data;

/**
 * 发表评论
 * 标题：发起了评论   详情：{{.comment}}
 */
@Data
public class AuditComment extends OperateAuditEvent {

    /**
     * 评论详情
     */
    @JsonProperty("comment")
    private String comment;

}
