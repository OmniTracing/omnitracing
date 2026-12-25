package io.omnitracing.observation.ai.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.util.Date;

/**
 * 完整 Knot 对话记录实体(每会话每轮一行,包含完整 AG-UI 协议事件流)。
 *
 * @since M2.4
 */
@Data
@TableName("obs_ai_diagnosis_conversation")
public class DiagnosisConversationPO implements Serializable {

    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 消息 ID
     */
    private String messageId;

    /**
     * Knot 平台返回的 conversation_id
     */
    private String aiConversationId;

    /**
     * 对话类型: TEAM/PERSONAL,见 {@link io.omnitracing.observation.ai.facade.enums.ConversationType}
     */
    private String conversationType;

    /**
     * 完整 AG-UI 协议对话 JSON
     */
    private String fullContent;

    /**
     * full_content 字节数
     */
    private Integer contentSize;

    /**
     * 创建时间
     */
    private Date createdAt;

    /**
     * 对话用户
     */
    private String createdBy;
}
