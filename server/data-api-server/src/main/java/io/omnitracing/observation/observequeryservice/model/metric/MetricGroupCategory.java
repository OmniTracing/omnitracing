package io.omnitracing.observation.observequeryservice.model.metric;

import lombok.Getter;

/**
 * 指标组分类枚举
 */
@Getter
public enum MetricGroupCategory {

    APM("APM", "应用性能指标", "🚀"),
    HOST("HOST", "机器基础设施指标", "💻"),
    PASS("PASS", "PaaS 监控指标", "📦"),
    FRONT("FRONT", "前端监控指标", "🌐"),
    LLM("LLM", "LLM 控指标", "🌐"),
    CUSTOM("CUSTOM", "应用自定义指标", "🎯");

    private final String code;
    private final String displayName;
    private final String icon;

    MetricGroupCategory(String code, String displayName, String icon) {
        this.code = code;
        this.displayName = displayName;
        this.icon = icon;
    }

    public static MetricGroupCategory fromCode(String code) {
        if (code == null || code.trim().isEmpty()) {
            return null;
        }
        String upper = code.trim().toUpperCase();
        for (MetricGroupCategory c : values()) {
            if (c.code.equalsIgnoreCase(upper)) {
                return c;
            }
        }
        return null;
    }
}
