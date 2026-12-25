package io.omnitracing.observation.observequeryservice.tool.support;

import io.omnitracing.observation.observequeryservice.config.FrontendMetricProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 前端聚合工具的指标清单仓库。
 *
 * <p>整份清单来自 Apollo 的单个配置项 {@code app.frontend.config}（JSON），
 * 仅用于 query_frontend_overview / query_frontend_error_breakdown /
 * query_api_group_stats 三个聚合工具，<b>不承担指标查询的准入校验</b>。
 * 用户自由查询指标请走通用工具 query_metric_series。
 *
 * <p>配置缺失或 JSON 非法时回落到内置默认清单；配置变更实时生效。
 */
@Slf4j
@Component
public class FrontendMetricRegistry {

    public static final String COMPUTE_INCREASE = "INCREASE";
    public static final String COMPUTE_QUANTILE = "QUANTILE";

    /** 总览角色 */
    public static final String ROLE_PV = "pv";
    public static final String ROLE_JS_ERROR = "js-error";
    public static final String ROLE_API_COUNT = "api-count";
    public static final String ROLE_API_FAIL_COUNT = "api-fail-count";
    public static final String ROLE_STATIC_COUNT = "static-count";
    public static final String ROLE_STATIC_SUCCESS_COUNT = "static-success-count";
    public static final String ROLE_FIRST_SCREEN_P95 = "first-screen-p95";
    public static final String ROLE_API_DURATION_P95 = "api-duration-p95";
    public static final String ROLE_STATIC_DURATION_P95 = "static-duration-p95";

    /** API 分组角色 */
    public static final String ROLE_TOTAL = "total";
    public static final String ROLE_STATUS_ERR = "status-err";
    public static final String ROLE_RETCODE_ERR = "retcode-err";

    private static final String CONFIG_PREFIX = "app.frontend";
    private static final String DEFAULT_SERVICE_LABEL = "service_name";

    public record MetricDef(String metricGroupKey,
                            String metricKey,
                            String alias,
                            String computeType,
                            Set<String> labels) {
    }

    private final FrontendMetricProperties properties;
    private final ConfigurableEnvironment environment;
    private final ObjectMapper objectMapper;

    private volatile String serviceLabel = DEFAULT_SERVICE_LABEL;
    private volatile Map<String, MetricDef> overview = Collections.emptyMap();
    private volatile Map<String, MetricDef> errorBreakdown = Collections.emptyMap();
    private volatile Map<String, MetricDef> apiGroup = Collections.emptyMap();

    public FrontendMetricRegistry(FrontendMetricProperties properties,
                                  ConfigurableEnvironment environment,
                                  ObjectMapper objectMapper) {
        this.properties = properties;
        this.environment = environment;
        this.objectMapper = objectMapper;
        rebuild();
    }

    public void refresh() {
        try {
            Binder.get(environment).bind(CONFIG_PREFIX, Bindable.ofInstance(properties));
            rebuild();
            log.info("前端聚合指标清单已刷新");
        } catch (Exception e) {
            log.error("前端聚合指标清单刷新失败, 沿用旧配置", e);
        }
    }

    @SuppressWarnings("unchecked")
    private void rebuild() {
        Map<String, Object> root = parseConfig(properties.getConfig());

        String label = DEFAULT_SERVICE_LABEL;
        Map<String, MetricDef> newOverview = Collections.emptyMap();
        Map<String, MetricDef> newError = Collections.emptyMap();
        Map<String, MetricDef> newApiGroup = Collections.emptyMap();

        if (root != null) {
            Object labelNode = root.get("serviceLabel");
            if (labelNode instanceof String text && !text.isBlank()) {
                label = text.trim();
            }
            newOverview = parseItems(asMap(root.get("overview")), false);
            newError = parseItems(asMap(root.get("errorBreakdown")), true);
            newApiGroup = parseItems(asMap(root.get("apiGroup")), false);
        }

        if (newOverview.isEmpty()) {
            newOverview = defaultOverview();
        }
        if (newError.isEmpty()) {
            newError = defaultErrorBreakdown();
        }
        if (newApiGroup.isEmpty()) {
            newApiGroup = defaultApiGroup();
        }

        this.serviceLabel = label;
        this.overview = Collections.unmodifiableMap(newOverview);
        this.errorBreakdown = Collections.unmodifiableMap(newError);
        this.apiGroup = Collections.unmodifiableMap(newApiGroup);
        log.info("前端聚合指标清单加载完成, serviceLabel={}, overview={}, error={}, apiGroup={}",
                serviceLabel, overview.size(), errorBreakdown.size(), apiGroup.size());
    }

    private Map<String, Object> parseConfig(String json) {
        if (json == null || json.isBlank()) {
            log.warn("未配置 app.frontend.config, 使用内置默认指标清单");
            return null;
        }
        try {
            return objectMapper.readValue(json, new TypeReference<Map<String, Object>>() {
            });
        } catch (Exception e) {
            log.error("app.frontend.config 解析失败, 使用内置默认指标清单", e);
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> asMap(Object node) {
        return node instanceof Map ? (Map<String, Object>) node : null;
    }

    private Map<String, MetricDef> parseItems(Map<String, Object> source, boolean forceIncrease) {
        Map<String, MetricDef> result = new LinkedHashMap<>();
        if (source == null || source.isEmpty()) {
            return result;
        }
        source.forEach((role, value) -> {
            Map<String, Object> item = asMap(value);
            if (item == null) {
                log.warn("跳过格式错误的指标配置: role={}", role);
                return;
            }
            String groupKey = asText(item.get("group"));
            String metricKey = asText(item.get("key"));
            if (groupKey.isEmpty() || metricKey.isEmpty()) {
                log.warn("跳过缺少 group 或 key 的指标配置: role={}", role);
                return;
            }
            String alias = asText(item.get("name"));
            result.put(role, new MetricDef(
                    groupKey,
                    metricKey,
                    alias.isEmpty() ? metricKey : alias,
                    resolveComputeType(role, forceIncrease),
                    toLabelSet(item.get("labels"))));
        });
        return result;
    }

    private static String asText(Object value) {
        return value instanceof String text ? text.trim() : "";
    }

    @SuppressWarnings("unchecked")
    private static Set<String> toLabelSet(Object value) {
        if (!(value instanceof List<?> list) || list.isEmpty()) {
            return Set.of();
        }
        Set<String> set = new LinkedHashSet<>();
        for (Object item : list) {
            if (item instanceof String text && !text.isBlank()) {
                set.add(text.trim());
            }
        }
        return Collections.unmodifiableSet(set);
    }

    /** 总览里耗时类指标（*p95）按分位值处理，其余按区间累计 */
    private static String resolveComputeType(String role, boolean forceIncrease) {
        if (!forceIncrease && role != null && role.contains("p95")) {
            return COMPUTE_QUANTILE;
        }
        return COMPUTE_INCREASE;
    }

    public String serviceLabel() {
        return serviceLabel;
    }

    public Map<String, MetricDef> overviewMetrics() {
        return overview;
    }

    public Map<String, MetricDef> errorMetrics() {
        return errorBreakdown;
    }

    public Map<String, MetricDef> apiGroupMetrics() {
        return apiGroup;
    }

    // ---------------------------------------------------------------- 内置兜底

    private static Map<String, MetricDef> defaultOverview() {
        Map<String, MetricDef> map = new LinkedHashMap<>();
        put(map, ROLE_PV, "fe_error", "fe_pv_log_cnt", COMPUTE_INCREASE);
        put(map, ROLE_JS_ERROR, "fe_error", "fe_normal_js_err_cnt", COMPUTE_INCREASE);
        put(map, ROLE_API_COUNT, "fe_api", "fe_api_log_cnt", COMPUTE_INCREASE);
        put(map, ROLE_API_FAIL_COUNT, "fe_api", "fe_api_status_err_cnt", COMPUTE_INCREASE);
        put(map, ROLE_STATIC_COUNT, "fe_assets_speed", "fe_assets_speed_log_cnt", COMPUTE_INCREASE);
        put(map, ROLE_STATIC_SUCCESS_COUNT, "fe_assets_speed", "fe_assets_speed_status_succ_cnt", COMPUTE_INCREASE);
        put(map, ROLE_FIRST_SCREEN_P95, "fe_performance", "fe_page_performance_firstScreenTiming_bucket", COMPUTE_QUANTILE);
        put(map, ROLE_API_DURATION_P95, "fe_api", "fe_api_duration_bucket", COMPUTE_QUANTILE);
        put(map, ROLE_STATIC_DURATION_P95, "fe_assets_speed", "fe_assets_speed_duration_bucket", COMPUTE_QUANTILE);
        return map;
    }

    private static Map<String, MetricDef> defaultErrorBreakdown() {
        Map<String, MetricDef> map = new LinkedHashMap<>();
        put(map, "js", "fe_error", "fe_normal_js_err_cnt", COMPUTE_INCREASE, "JS执行错误");
        put(map, "promise", "fe_error", "fe_normal_promise_err_cnt", COMPUTE_INCREASE, "Promise错误");
        put(map, "ajax", "fe_error", "fe_normal_ajax_err_cnt", COMPUTE_INCREASE, "Ajax请求异常");
        put(map, "http-status", "fe_api", "fe_api_status_err_cnt", COMPUTE_INCREASE, "HTTP status失败");
        put(map, "retcode", "fe_api", "fe_api_retcode_err_cnt", COMPUTE_INCREASE, "retcode异常");
        put(map, "js-load", "fe_error", "fe_normal_js_load_err_cnt", COMPUTE_INCREASE, "JS加载错误");
        put(map, "css-load", "fe_error", "fe_normal_css_load_err_cnt", COMPUTE_INCREASE, "CSS加载错误");
        put(map, "pic", "fe_error", "fe_normal_pic_load_err_cnt", COMPUTE_INCREASE, "图片加载异常");
        put(map, "blank-screen", "fe_error", "fe_normal_blank_screen_cnt", COMPUTE_INCREASE, "白屏错误");
        return map;
    }

    private static Map<String, MetricDef> defaultApiGroup() {
        Map<String, MetricDef> map = new LinkedHashMap<>();
        Set<String> labels = Set.of("status", "url");
        map.put(ROLE_TOTAL, new MetricDef("fe_api", "fe_api_log_cnt", "api总请求数", COMPUTE_INCREASE, labels));
        map.put(ROLE_STATUS_ERR, new MetricDef("fe_api", "fe_api_status_err_cnt", "HTTP status失败数", COMPUTE_INCREASE, labels));
        map.put(ROLE_RETCODE_ERR, new MetricDef("fe_api", "fe_api_retcode_err_cnt", "返回码失败数", COMPUTE_INCREASE, labels));
        return map;
    }

    private static void put(Map<String, MetricDef> map, String role, String groupKey, String metricKey, String computeType) {
        map.put(role, new MetricDef(groupKey, metricKey, metricKey, computeType, Set.of()));
    }

    private static void put(Map<String, MetricDef> map, String role, String groupKey, String metricKey,
                            String computeType, String alias) {
        map.put(role, new MetricDef(groupKey, metricKey, alias, computeType, Set.of()));
    }
}
