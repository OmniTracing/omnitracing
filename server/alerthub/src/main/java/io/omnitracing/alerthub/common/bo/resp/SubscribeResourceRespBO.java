package io.omnitracing.alerthub.common.bo.resp;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * @create 2024/4/17 10:29
 * @description 资源订阅存在redis中的BO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class SubscribeResourceRespBO implements Serializable {

    /**
     * 资源名称
     */
    private String resourceName;

    /**
     * 资源类型
     */
    private String resourceType;
}
