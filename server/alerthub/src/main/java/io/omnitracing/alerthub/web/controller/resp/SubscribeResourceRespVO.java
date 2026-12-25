package io.omnitracing.alerthub.web.controller.resp;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * @create 2024/4/9 10:58
 * @description 订阅资源对象
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class SubscribeResourceRespVO {

    /**
     * 资源名称
     */
    private String resourceName;

    /**
     * 资源类型
     */
    private String resourceType;

    /**
     * 是否有订阅过
     */
    private Boolean hasSubscribe = Boolean.FALSE;

    public SubscribeResourceRespVO(String resourceName, String resourceType) {
        this.resourceName = resourceName;
        this.resourceType = resourceType;
    }
}
