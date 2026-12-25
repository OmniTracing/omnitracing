package io.omnitracing.alerthub.common.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Arrays;

/**
 * @create 2024/2/23 11:22
 * @description apollo的env参数映射
 */
@AllArgsConstructor
@Getter
public enum EnvEnum {

    UAT("UAT"),
    FAT("FAT"),
    PRO("PRO");

    String name;

    public static EnvEnum of(String name) {
        return Arrays.stream(EnvEnum.values()).filter(item->item.getName().equals(name)).findAny().orElse(null);
    }
}
