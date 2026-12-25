package io.omnitracing.observation.core.common.enums;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

/**
 * @create 2025/10/20 14:46
 * @description TODO
 */
@Getter
@AllArgsConstructor
@Slf4j
public enum TargetType {

    BACKEND("backend", "service_name"),
    FRONTEND("frontend", "service_name"),
    FLINK("flink", "service_name"),
    PASS_COMPONENT("pass_component", "instance_id"),
    ;

    private final String name;

    private final String labelKey;

    /**
     * 返回targetType对应的labelKey，默认返回backend
     * @param name targetType
     * @return target label key
     */
    public static String getLabelKey(String name) {
        for (TargetType t : TargetType.values()) {
            if (t.name.equals(name)) {
                return t.labelKey;
            }
        }
        log.warn("get targetType {} error, default use backend", name);
        return BACKEND.getLabelKey();
    }
}
