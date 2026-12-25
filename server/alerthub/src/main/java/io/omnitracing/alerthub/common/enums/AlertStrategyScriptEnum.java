package io.omnitracing.alerthub.common.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * @date 2025/10/11
 * @description 告警策略脚本符号枚举
 */
@Getter
@AllArgsConstructor
public enum AlertStrategyScriptEnum {

    AND(" && "),
    OR(" || "),
    ;

    String code;

}
