package io.omnitracing.observation.ai.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.omnitracing.observation.ai.entity.base.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * Agent 对话回答反馈记录实体。
 *
 * <p>每条记录表示一个用户对一条 AI 回复消息（{@link AiMessageRecord#getMessageId()}）的反馈，
 * 支持点赞（LIKE）和点踩（DISLIKE），并可附带可选的反馈文本。</p>
 *
 * <p>唯一约束 {@code (message_id, feedback_user)} 保证同一用户对同一消息仅保留一条反馈，
 * 重复提交走 upsert 语义（更新而非新增）。</p>
 *
 * @date 2026/7/9
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("obs_ai_message_feedback")
public class ChatFeedbackPO extends BaseEntity {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 消息唯一 ID（对应 {@link AiMessageRecord#getMessageId()}，MyBatis-Plus IdWorker 雪花 ID）
     */
    private String messageId;

    /**
     * 会话 ID（对应 {@link AiMessageRecord#getSessionId()}，冗余存储便于看板按会话聚合统计）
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
