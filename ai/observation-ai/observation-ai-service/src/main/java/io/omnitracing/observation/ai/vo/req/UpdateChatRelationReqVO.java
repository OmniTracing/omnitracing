package io.omnitracing.observation.ai.vo.req;

import lombok.Data;

/**
 * @date 2026/7/7
 * @description 更新会话关系请求VO
 */
@Data
public class UpdateChatRelationReqVO {

    private Long sessionId;

    private String title;
}
