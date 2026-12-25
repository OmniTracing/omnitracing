package io.omnitracing.observation.ai.vo.req;

import lombok.Data;

/**
 * 删除会话关系请求VO
 *
 * @date 2026/7/7
 */
@Data
public class DeleteRelationReqVO {

    /** 会话ID（主键） */
    private Long sessionId;
}