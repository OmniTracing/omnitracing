package io.omnitracing.observation.ai.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 分析提交响应 VO
 * AlertHub 调用 /submit 后拿到 sessionId 透传给前端
 *
 * @date 2026/7/6
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class SubmitResultVO {

    /** 会话ID，前端用于后续建立 SSE 连接或查询消息 */
    private Long sessionId;
}