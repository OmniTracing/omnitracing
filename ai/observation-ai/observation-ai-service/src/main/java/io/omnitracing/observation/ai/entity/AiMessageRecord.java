package io.omnitracing.observation.ai.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.omnitracing.observation.ai.dto.chat.AiMessageRecordExtDTO;
import io.omnitracing.observation.ai.entity.base.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * @date 2026/6/30
 * @description AI对话消息记录实体
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("obs_ai_message_record")
public class AiMessageRecord extends BaseEntity {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * Knot 远端消息唯一 id(32 位十六进制字符串,首轮 system 消息可空)
     */
    private String messageId;

    /**
     * 故障AI会话ID
     */
    private Long sessionId;

    /**
     * USER/AI
     */
    private String senderType;

    /**
     * 用户发送时为用户名，AI发送时为Knot
     */
    private String sender;

    /**
     * 线程内消息序号
     */
    private Integer seqNo;

    /**
     * 扩展参数
     * @see AiMessageRecordExtDTO
     */
    private String ext;

    /**
     * 消息正文
     */
    private String content;
}