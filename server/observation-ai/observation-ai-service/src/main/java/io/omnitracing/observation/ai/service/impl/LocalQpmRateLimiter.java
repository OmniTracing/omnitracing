package io.omnitracing.observation.ai.service.impl;

import com.google.common.util.concurrent.RateLimiter;
import io.omnitracing.observation.ai.config.DiagnosisAppConfig;
import io.omnitracing.observation.ai.service.DiagnosisRateLimiterService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * @description JVM 本地 QPM 限流器(基于 Guava RateLimiter 的 SmoothBursty 模式)。
 */
@Slf4j
@Component("localQpmRateLimiter")
public class LocalQpmRateLimiter implements DiagnosisRateLimiterService {

    static final String MODE = "local";
    /** 多实例兜底：每实例独立的 Guava RateLimiter，默认 3 QPM（3~5 实例时总 QPM≈9~15）。 */
    private static final int DEFAULT_LIMIT = 3;
    private static final int DEFAULT_WINDOW_SECONDS = 60;

    private final DiagnosisAppConfig appConfig;
    private final RateLimiter rateLimiter;

    @Autowired
    public LocalQpmRateLimiter(DiagnosisAppConfig appConfig) {
        this.appConfig = appConfig;
        this.rateLimiter = buildRateLimiter();
    }

    @Override
    public boolean tryAcquire() {
        return rateLimiter.tryAcquire();
    }

    @Override
    public String mode() {
        return MODE;
    }

    private RateLimiter buildRateLimiter() {
        int configuredLimit = positiveOrDefault(appConfig.getAgentQpmLimit(), DEFAULT_LIMIT);
        int limit = Math.min(configuredLimit, DEFAULT_LIMIT);
        int windowSeconds = positiveOrDefault(appConfig.getLimitWindowSeconds(), DEFAULT_WINDOW_SECONDS);
        double permitsPerSecond = (double) limit / windowSeconds;
        log.info("[local-rate-limiter] Guava SmoothBursty rate={} permits/s (limit={}/{}s, configuredLimit={})",
                permitsPerSecond, limit, windowSeconds, configuredLimit);
        return RateLimiter.create(permitsPerSecond);
    }

    private int positiveOrDefault(Integer value, int defaultValue) {
        return value == null || value <= 0 ? defaultValue : value;
    }
}