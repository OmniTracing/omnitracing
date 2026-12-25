package io.omnitracing.alerthub.repository.domain;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * @create 2024/4/9 14:19
 * @description 资源订阅关系对象
 */
@TableName("hub_subscribe_resource")
@Data
public class SubscribeResourcePO extends BaseEntity{

    /**
     * 资源名称
     */
    private String resourceName;

    /**
     * 资源类型
     * @see io.omnitracing.alerthub.common.enums.ResourceTypeEnum
     */
    private String resourceType;

    /**
     * 订阅资源的人
     */
    private Long userId;
}
