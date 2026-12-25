package io.omnitracing.observation.ai.dto.chat;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * @date 2026/6/30
 * @description 保存消息记录请求DTO
 */
@Data
@AllArgsConstructor
@Builder
@NoArgsConstructor
public class SaveMessageRequestDTO {

    /**
     * 会话ID
     */
    private Long sessionId;

    /**
     * 发送者类型（USER/AI）
     * @see io.omnitracing.observation.ai.enums.SenderTypeEnum
     */
    private String senderType;

    /**
     * 发送者（用户发送时为用户名，AI发送时为Knot）
     */
    private String sender;

    /**
     * 线程内消息序号
     */
    private Integer seqNo;

    /**
     * 消息正文
     */
    private String content;

    /**
     * AI消息记录扩展信息
     */
    private AiMessageRecordExtDTO aiMessageRecordExtDTO;
}