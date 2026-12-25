package io.omnitracing.observation.core.model;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import lombok.Data;

import java.io.Serializable;
import java.util.Date;

/**
 * @create 2025/10/24 11:06
 * @description TODO
 */
@Data
public class BaseModel implements Serializable {
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 创建人
     */
    private String createBy;

    /**
     * 更新人
     */
    private String updateBy;

    /**
     * 创建时间
     */
    private Date createAt;

    /**
     * 更新时间
     */
    private Date updateAt;

    /**
     * 删除标识
     */
    private Integer deleted;
}
