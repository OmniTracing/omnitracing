package io.omnitracing.alerthub.common.enums;

import lombok.Getter;

import java.util.Arrays;

/**
 *
 * @create 2024/3/13 17:18
 */
@Getter
public enum ConfigStatusEnum {

    /**
     * 启用
     */
    ENABLED("enabled", "启用"),

    /**
     * 停用
     */
    DISABLED("disabled", "停用"),

    ;

    private String code;
    private String name;

    ConfigStatusEnum(String code, String name) {
        this.code = code;
        this.name = name;
    }

    public static ConfigStatusEnum getByCode(String code) {
        return Arrays.stream(ConfigStatusEnum.values()).filter(t -> t.code.equals(code)).findAny().orElse(null);
    }

}
