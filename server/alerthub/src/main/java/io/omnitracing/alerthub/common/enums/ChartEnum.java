package io.omnitracing.alerthub.common.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Arrays;

/**
 * @create 2024/2/26 15:12
 * @description 统计图类型
 */
@AllArgsConstructor
@Getter
public enum ChartEnum {

    SERVICE_ERROR_OVERVIEW(1, "服务异常分布概况"),
    ALERT_TYPE_OVERVIEW(2, "告警类型分布概况"),
    DALIY_ERROR_RATE_OVERVIEW(3, "日常告警趋势"),
    DALIY_ERROR_RATE_DE_NOISE_RATE_OVERVIEW(4,"每日告警/降噪对比趋势"),
    ;

    Integer code;
    String desc;

    public static ChartEnum of(Integer code) {
        return Arrays.stream(ChartEnum.values()).filter(item -> item.getCode().equals(code)).findAny().orElse(null);
    }
}
