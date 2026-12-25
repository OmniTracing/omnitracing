package io.omnitracing.observation.ai.dto.chat;

import io.omnitracing.observation.ai.entity.AiMessageRecord;
import lombok.Data;

import java.util.List;

/**
 * 消息记录游标分页响应 DTO
 *
 * @date 2026/7/1
 */
@Data
public class MessageRecordPageDTO {
    /** 消息列表 */
    private List<AiMessageRecord> list;
    /** 下一页游标（最后一条的 seqNo，无更多时为 null） */
    private Integer nextCursor;
    /** 是否还有更多数据 */
    private Boolean hasMore;
}
