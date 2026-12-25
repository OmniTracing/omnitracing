package io.omnitracing.observation.ai.entity.base;

import com.baomidou.mybatisplus.annotation.TableField;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 实体公共基类
 *
 */
@Data
public abstract class BaseEntity {

    /**
     * 创建时间
     */
    private LocalDateTime createdAt;

    /**
     * 更新时间
     */
    private LocalDateTime updatedAt;

    /**
     * 逻辑删除（0=未删除，删除时赋值为当前记录的主键id）
     */
    @TableField(condition = "%s=0")
    private Long isDeleted = 0L;
}