package io.omnitracing.observation.core.common.enums.metric;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * @create 2025/10/13 16:12
 * @description TODO
 */
@Getter
@AllArgsConstructor
public enum MetricGroupType {
    SUM("sum"),
    AVG("avg"),
    MAX("max"),
    MIN("min"),
    COUNT("count");
    final String name;
}
