package io.omnitracing.alerthub.common.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * @create 2024/4/9 11:07
 * @description 资源类型
 */
@AllArgsConstructor
@Getter
public enum ResourceTypeEnum {

    DUBBO_API("Dubbo接口"),
    HTTP_URL("Http接口"),
    SERVICE_NAME("服务名"),
    ;

    String desc;

    public static ResourceTypeEnum of(String name) {
        if (name == null) {
            return null;
        }
        for (ResourceTypeEnum value : ResourceTypeEnum.values()) {
            if (value.name().equals(name)) {
                return value;
            }
        }
        return null;
    }

    public static String getDesc(String name) {
        ResourceTypeEnum matchEnum = ResourceTypeEnum.of(name);
        if (matchEnum == null) {
            return null;
        }
        return matchEnum.getDesc();
    }
}
