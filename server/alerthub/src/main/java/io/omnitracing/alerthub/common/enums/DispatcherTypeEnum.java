package io.omnitracing.alerthub.common.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Arrays;

/**
 * @create 2024/2/20 20:09
 * @description 告警的智能分派类型枚举
 */
@AllArgsConstructor
@Getter
public enum DispatcherTypeEnum {

    MANUAL(1, "手动分派"),
    SMART(2, "智能分派");

    Integer code;
    String desc;

    public static DispatcherTypeEnum of(int code) {
        return Arrays.stream(DispatcherTypeEnum.values()).filter(item -> item.getCode() == code).findAny().orElse(null);
    }
}
