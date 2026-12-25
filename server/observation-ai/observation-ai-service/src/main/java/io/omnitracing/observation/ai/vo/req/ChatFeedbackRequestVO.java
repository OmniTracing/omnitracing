package io.omnitracing.observation.ai.vo.req;

import lombok.Data;

/**
 * 提交对话反馈请求 VO（面向前端，Controller 层使用）
 *
 * @date 2026/7/9
 */
@Data
public class ChatFeedbackRequestVO {

    /**
     * 消息唯一 ID（前端通过 GET /measure/record/page 获取）
     */
    private String messageId;

    /**
     * 会话 ID
     */
    private Long sessionId;

    /**
     * 反馈类型：LIKE-点赞 / DISLIKE-点踩
     *
     * @see io.omnitracing.observation.ai.enums.FeedbackTypeEnum
     */
    private String feedbackType;

    /**
     * 用户返回的反馈文本（可选，点踩场景鼓励填写）
     */
    private String feedbackContent;

    /**
     * 反馈用户标识（用户名）
     */
    private String feedbackUser;
}
