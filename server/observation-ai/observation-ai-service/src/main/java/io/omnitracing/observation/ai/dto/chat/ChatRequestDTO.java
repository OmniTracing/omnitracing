package io.omnitracing.observation.ai.dto.chat;

import lombok.Data;

/**
 * 用户提问请求DTO
 *
 * @date 2026/6/30
 */
@Data
public class ChatRequestDTO {

    /** 会话ID */
    private Long sessionId;

    /** 发送者（用户名） */
    private String sender;

    /** 用户提问内容 */
    private String content;

    /**
     * 和ai对话的conversationId
     */
    private String conversationId;

    /**
     * 是否拉之前堆积的流数据
     */
    private boolean pumpStream = false;
}