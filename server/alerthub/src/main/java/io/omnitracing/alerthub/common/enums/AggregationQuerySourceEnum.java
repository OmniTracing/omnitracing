package io.omnitracing.alerthub.common.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * @create 2024/2/26 16:51
 * @description
 */
@Getter
@AllArgsConstructor
public enum AggregationQuerySourceEnum {

    ALERT_HUB(0,"夜莺平台"),
    EFFICIENCY(1,"效能平台");

    Integer code;
    String name;
}
