package io.omnitracing.observation.core.common.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * @create 2025/11/12 20:55
 * @description TODO
 */
@AllArgsConstructor
@Getter
public enum EnvEnums {
    UAT("uat"),
    PRE("pre"),
    GREY("grey"),
    PROD("prod")
    ;


    private final String code;

}
