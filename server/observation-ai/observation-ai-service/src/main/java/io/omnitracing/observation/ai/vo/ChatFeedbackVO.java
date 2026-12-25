package io.omnitracing.observation.ai.vo;

import lombok.Data;

/**
 * 对话反馈查询结果 VO（含点赞/点踩统计 + 当前用户反馈状态）
 *
 * @date 2026/7/9
 */
@Data
public class ChatFeedbackVO {

    /**
     * 消息唯一 ID
     */
    private String messageId;

    /**
     * 点赞总数
     */
    private Integer likeCount;

    /**
     * 点踩总数
     */
    private Integer dislikeCount;

    /**
     * 当前用户的反馈类型（LIKE/DISLIKE），null 表示未反馈
     *
     * @see io.omnitracing.observation.ai.enums.FeedbackTypeEnum
     */
    private String currentUserFeedback;

    /**
     * 当前用户的反馈文本，null 表示未填写
     */
    private String currentUserFeedbackContent;
}
