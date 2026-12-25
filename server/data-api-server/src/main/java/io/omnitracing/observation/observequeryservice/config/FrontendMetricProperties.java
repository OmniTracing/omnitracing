package io.omnitracing.observation.observequeryservice.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * 前端聚合工具的指标清单配置（Apollo）。
 *
 * <p>整份清单放在<b>一个</b>配置项 {@code app.frontend.config} 里，值为 JSON，
 * 示例见 {@code src/main/resources/apollo/frontend-metrics.properties}。
 *
 * <p>JSON 结构：
 * <pre>
 * {
 *   "serviceLabel": "service_name",
 *   "overview":       { "角色": {"group": "指标组", "key": "指标名"} },
 *   "errorBreakdown": { "分类": {"group": "指标组", "key": "指标名", "name": "展示名"} },
 *   "apiGroup":       { "角色": {"group": "指标组", "key": "指标名", "labels": ["status"]} }
 * }
 * </pre>
 *
 * <p>配置为空或解析失败时回落到代码内置默认清单，保证 Apollo 不可用时服务仍可用。
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "app.frontend")
public class FrontendMetricProperties {

    /** 完整指标清单 JSON */
    private String config;
}
