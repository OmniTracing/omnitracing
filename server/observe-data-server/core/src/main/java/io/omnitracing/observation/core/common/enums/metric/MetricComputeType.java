package io.omnitracing.observation.core.common.enums.metric;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * @create 2025/10/13 16:03
 * @description TODO
 */
@AllArgsConstructor
@Getter
public enum MetricComputeType {
    RATE("rate"),
    INCREASE("increase"),
    QUANTILE("quantile"),
    ORIGIN("origin");

    private final String name;
}
