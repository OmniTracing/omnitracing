package io.omnitracing.alerthub.common.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * @create 2024/2/27 17:23
 * @description
 */
@AllArgsConstructor
@Getter
public enum IndicatorDataEnum {

    MTTR(1,"平均故障修复时间"),
    MTTA(2,"平均故障响应时间"),
    MTTD(3,"平均故障发现时间"),
    DENOISE(4,"降噪比");

    int code;
    String desc;
}
