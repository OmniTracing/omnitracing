package io.omnitracing.observation.ai.service.impl;

import io.omnitracing.observation.ai.config.DiagnosisAppConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DiagnosisRateLimiterRouterTest {

    private DiagnosisAppConfig config;
    private RedisQpmRateLimiter redisLimiter;
    private LocalQpmRateLimiter localLimiter;
    private AtomicLong now;
    private DiagnosisRateLimiterRouter router;

    @BeforeEach
    void setUp() {
        config = mock(DiagnosisAppConfig.class);
        redisLimiter = mock(RedisQpmRateLimiter.class);
        localLimiter = mock(LocalQpmRateLimiter.class);
        now = new AtomicLong(1_000L);
        router = new DiagnosisRateLimiterRouter(
                config, redisLimiter, localLimiter, now::get);
        when(config.getLimitMode()).thenReturn("redis");
        when(config.getLimitRedisProbeIntervalMs()).thenReturn(5_000L);
        when(redisLimiter.isRedisAvailable()).thenReturn(true);
    }

    @Test
    void fallsBackLocallyForTheSameRequestWhenRedisFails() {
        when(redisLimiter.isHealthy()).thenReturn(true, false);
        when(redisLimiter.tryAcquire()).thenReturn(true);
        when(localLimiter.tryAcquire()).thenReturn(false);

        assertFalse(router.tryAcquire());

        verify(redisLimiter).tryAcquire();
        verify(localLimiter).tryAcquire();
    }

    @Test
    void probesRedisAgainAfterConfiguredInterval() {
        when(redisLimiter.isHealthy()).thenReturn(false);
        when(localLimiter.tryAcquire()).thenReturn(true);

        assertTrue(router.tryAcquire());
        verify(redisLimiter, never()).tryAcquire();

        now.addAndGet(5_000L);
        when(redisLimiter.isHealthy()).thenReturn(false, true);
        when(redisLimiter.tryAcquire()).thenReturn(true);

        assertTrue(router.tryAcquire());
        verify(redisLimiter).tryAcquire();
    }
}
