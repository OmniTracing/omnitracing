package io.omnitracing.alerthub.common.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * @date 2025/10/11
 * @description 告警分派策略操作符枚举
 */
@Getter
@AllArgsConstructor
public enum AlertStrategyOperatorEnum {

    EQUAL("=="),
    NOT_EQUAL("!="),
    ;

    String code;

    public static AlertStrategyOperatorEnum getCode(String operator) {
        for (AlertStrategyOperatorEnum value : AlertStrategyOperatorEnum.values()) {
            if (value.code.equals(operator)) {
                return value;
            }
        }
        return null;
    }
}
