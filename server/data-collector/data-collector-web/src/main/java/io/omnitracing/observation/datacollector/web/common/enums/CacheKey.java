package io.omnitracing.observation.datacollector.web.common.enums;

/**
 * 缓存 Key 枚举
 */
public enum CacheKey {

    /**
     * 指标拉取分布式锁 key
     */
    PAAS_METRIC_DATA_PULL_LOCK("data-collector:paas:metric:pull:lock/%s/%s/%s"),

    /**
     * 指标去重缓存 key
     */
    PAAS_METRIC_DISTINCT_KEY("data-collector:paas:metric:distinct/%s/%s/%s"),

    /**
     * 指标拉取上次成功时间
     */
    PAAS_METRIC_LAST_SUCCESS_TIME("data-collector:paas:metric:last_success_time/%s/%s/%s");

    private final String pattern;

    CacheKey(String pattern) {
        this.pattern = pattern;
    }

    public String format(Object... args) {
        return String.format(pattern, args);
    }
}
