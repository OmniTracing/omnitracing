package io.omnitracing.alerthub.common.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Arrays;

/**
 * @create 2026/09/18 11:43
 * @description 告警策略类型：全局策略 / 针对单个告警规则ID的策略
 */
@AllArgsConstructor
@Getter
public enum AlertStrategyTypeEnum {

    /**
     * 全局策略
     */
    GLOBAL(1, "全局策略"),

    /**
     * 指定告警规则策略
     */
    SINGLE_RULE(2, "指定告警规则策略");

    /**
     * 策略类型
     */
    private final int code;

    /**
     * 描述
     */
    private final String desc;

    public static AlertStrategyTypeEnum of(int code) {
        return Arrays.stream(AlertStrategyTypeEnum.values()).filter(item -> item.getCode() == code).findAny().orElse(null);
    }

}
