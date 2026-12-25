package io.omnitracing.observation.core.common.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * @create 2025/10/16 20:52
 * @description TODO
 */
@AllArgsConstructor
@Getter
public enum IntervalEnums {

    ONE_MINUTE(60, "1m"),
    TWO_MINUTE(120, "2m"),
    FIVE_MINUTE(300, "5m"),
    TEN_MINUTE(600, "10m"),
    THIRTY_MINUTE(1800, "30m"),
    SIXTY_MINUTE(3600, "60m"),
    ;

    private final int second;
    private final String alias;
}
