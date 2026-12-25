package io.omnitracing.observation.ai.service.impl;

import io.omnitracing.observation.ai.config.DiagnosisAppConfig;
import io.omnitracing.observation.ai.service.DiagnosisRateLimiterService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicLong;
import java.util.function.LongSupplier;

/**
 * 全局 QPM 限流路由。
 *
 * <p>默认使用 Redis GCRA。Redis 运行时异常后，本次请求立即回退本地限流，
 * 后续按配置间隔放行单个 Redis 探测请求；探测成功后自动恢复全局限流。</p>
 */
@Slf4j
@Primary
@Component("diagnosisRateLimiterRouter")
public class DiagnosisRateLimiterRouter implements DiagnosisRateLimiterService {

    private static final long DEFAULT_PROBE_INTERVAL_MILLIS = 5_000L;

    private final DiagnosisAppConfig appConfig;
    private final RedisQpmRateLimiter redisLimiter;
    private final LocalQpmRateLimiter localLimiter;
    private final LongSupplier currentTimeMillis;
    private final AtomicLong nextRedisProbeAt = new AtomicLong();

    @Autowired
    public DiagnosisRateLimiterRouter(DiagnosisAppConfig appConfig,
                                      RedisQpmRateLimiter redisLimiter,
                                      LocalQpmRateLimiter localLimiter) {
        this(appConfig, redisLimiter, localLimiter, System::currentTimeMillis);
    }

    DiagnosisRateLimiterRouter(DiagnosisAppConfig appConfig,
                               RedisQpmRateLimiter redisLimiter,
                               LocalQpmRateLimiter localLimiter,
                               LongSupplier currentTimeMillis) {
        this.appConfig = appConfig;
        this.redisLimiter = redisLimiter;
        this.localLimiter = localLimiter;
        this.currentTimeMillis = currentTimeMillis;
    }

    @Override
    public boolean tryAcquire() {
        String mode = configuredMode();
        if (LocalQpmRateLimiter.MODE.equalsIgnoreCase(mode)) {
            return localLimiter.tryAcquire();
        }
        if (!RedisQpmRateLimiter.MODE.equalsIgnoreCase(mode)) {
            log.warn("[rate-limiter-router] unknown mode={}, fallback to local", mode);
            return localLimiter.tryAcquire();
        }
        if (!redisLimiter.isRedisAvailable()) {
            return localLimiter.tryAcquire();
        }
        if (!redisLimiter.isHealthy() && !reserveRedisProbe()) {
            return localLimiter.tryAcquire();
        }
        return tryAcquireFromRedis();
    }

    @Override
    public String mode() {
        if (!RedisQpmRateLimiter.MODE.equalsIgnoreCase(configuredMode())) {
            return LocalQpmRateLimiter.MODE;
        }
        return redisLimiter.isRedisAvailable() && redisLimiter.isHealthy()
                ? RedisQpmRateLimiter.MODE
                : LocalQpmRateLimiter.MODE;
    }

    private String configuredMode() {
        String mode = appConfig.getLimitMode();
        return mode == null || mode.trim().isEmpty()
                ? RedisQpmRateLimiter.MODE
                : mode.trim();
    }

    private boolean tryAcquireFromRedis() {
        boolean acquired = redisLimiter.tryAcquire();
        if (redisLimiter.isHealthy()) {
            nextRedisProbeAt.set(0L);
            return acquired;
        }
        scheduleNextRedisProbe();
        return localLimiter.tryAcquire();
    }

    private boolean reserveRedisProbe() {
        long now = currentTimeMillis.getAsLong();
        long nextProbeAt = nextRedisProbeAt.get();
        long interval = probeIntervalMillis();
        if (nextProbeAt == 0L) {
            nextRedisProbeAt.compareAndSet(0L, now + interval);
            return false;
        }
        return now >= nextProbeAt
                && nextRedisProbeAt.compareAndSet(nextProbeAt, now + interval);
    }

    private void scheduleNextRedisProbe() {
        nextRedisProbeAt.set(currentTimeMillis.getAsLong() + probeIntervalMillis());
    }

    private long probeIntervalMillis() {
        Long configured = appConfig.getLimitRedisProbeIntervalMs();
        return configured == null || configured <= 0L
                ? DEFAULT_PROBE_INTERVAL_MILLIS
                : configured;
    }
}