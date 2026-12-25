package io.omnitracing.observation.ai.dto.chat;

import io.omnitracing.observation.ai.entity.AiMessageRelation;
import lombok.Data;

import java.util.List;

/**
 * 会话列表游标分页响应 DTO
 *
 * @date 2026/7/2
 */
@Data
public class SessionPageDTO {
    /** 会话列表 */
    private List<AiMessageRelation> list;
    /** 下一页游标（最后一条的 id，无更多时为 null） */
    private Long nextCursor;
    /** 是否还有更多数据 */
    private Boolean hasMore;
}