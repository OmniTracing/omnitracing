package io.omnitracing.observation.ai.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 提交对话反馈请求 DTO（Service 层使用）
 *
 * @date 2026/7/9
 */
@Data
@AllArgsConstructor
@Builder
@NoArgsConstructor
public class ChatFeedbackRequestDTO {

    /**
     * 消息唯一 ID（对应 AiMessageRecord.messageId）
     */
    private String messageId;

    /**
     * 会话 ID（对应 AiMessageRecord.sessionId，冗余存储便于统计）
     */
    private Long sessionId;

    /**
     * 反馈类型：LIKE-点赞 / DISLIKE-点踩
     *
     * @see io.omnitracing.observation.ai.enums.FeedbackTypeEnum
     */
    private String feedbackType;

    /**
     * 用户返回的反馈文本（可选）
     */
    private String feedbackContent;

    /**
     * 反馈用户标识（用户名）
     */
    private String feedbackUser;
}
