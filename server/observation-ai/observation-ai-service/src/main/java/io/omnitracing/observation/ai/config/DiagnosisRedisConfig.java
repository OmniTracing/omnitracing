package io.omnitracing.observation.ai.config;

import lombok.extern.slf4j.Slf4j;
import org.redisson.Redisson;
import org.redisson.api.RedissonClient;
import org.redisson.config.Config;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Redisson 客户端配置(模块 D 限流主实现依赖)。
 *
 * <p><b>容错策略:</b>Redisson Bean 创建失败时仅 {@code log.warn},
 * <em>不抛异常阻断启动</em>,并返回 null 让 {@code RedisQpmRateLimiter}
 * 检测到后由 {@code DiagnosisRateLimiterRouter} 自动降级到 JVM 本地滑动窗口限流。</p>
 *
 * <p>配置项见 {@link DiagnosisAppConfig}:</p>
 * <ul>
 *   <li>{@code diagnosis.redis.address} — 形如 {@code redis://127.0.0.1:6379}</li>
 *   <li>{@code diagnosis.redis.connection-timeout} — 单位 ms,默认 3000</li>
 *   <li>{@code diagnosis.redis.database} — 默认 0</li>
 * </ul>
 *
 * @since M1.4 (Story 135358488 模块 D)
 */
@Slf4j
@Configuration
public class DiagnosisRedisConfig {

    private final DiagnosisAppConfig appConfig;

    public DiagnosisRedisConfig(DiagnosisAppConfig appConfig) {
        this.appConfig = appConfig;
    }

    @Bean(destroyMethod = "shutdown")
    RedissonClient diagnosisRedissonClient() {
        String address = appConfig.getRedisAddress();
        if (address == null || address.trim().isEmpty()) {
            log.warn("[diagnosis-redis] diagnosis.redis.address is empty, RedissonClient disabled (fallback to local rate limiter)");
            return null;
        }
        try {
            Config config = new Config();
            int timeout = appConfig.getRedisConnectionTimeout() == null
                    ? 3000 : appConfig.getRedisConnectionTimeout();
            int database = appConfig.getRedisDatabase() == null
                    ? 0 : appConfig.getRedisDatabase();
            config.useSingleServer()
                    .setAddress(address)
                    .setConnectTimeout(timeout)
                    .setTimeout(timeout)
                    .setDatabase(database);
            String password = appConfig.getRedisPassword();
            if (password != null && !password.trim().isEmpty()) {
                config.useSingleServer().setPassword(password.trim());
            }
            RedissonClient client = Redisson.create(config);
            log.info("[diagnosis-redis] RedissonClient ready. address={}, database={}, timeout={}ms",
                    address, database, timeout);
            return client;
        } catch (Exception ex) {
            log.warn("[diagnosis-redis] RedissonClient init failed, fallback to local rate limiter. address={}, cause={}",
                    address, ex.getMessage());
            return null;
        }
    }
}
