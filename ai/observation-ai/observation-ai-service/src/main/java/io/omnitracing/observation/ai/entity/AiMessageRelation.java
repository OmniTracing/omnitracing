package io.omnitracing.observation.ai.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.omnitracing.observation.ai.entity.base.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * @date 2026/6/30
 * @description AI消息关联实体
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("obs_ai_message_relation")
public class AiMessageRelation extends BaseEntity {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 会话id
     */
    private Long sessionId;

    /**
     * 对话标题
     */
    private String title;

    /**
     * 创建人
     */
    private String createdBy;

    /**
     * 更新人
     */
    private String updatedBy;
}
