package io.omnitracing.observation.ai.service.impl;

import io.omnitracing.observation.ai.config.DiagnosisAppConfig;
import io.omnitracing.observation.ai.service.DiagnosisRateLimiterService;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RScript;
import org.redisson.api.RedissonClient;
import org.redisson.client.codec.StringCodec;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.Collections;

/**
 * @description Redis QPM 限流(GCRA 实现)。
 */
@Slf4j
@Component("redisQpmRateLimiter")
public class RedisQpmRateLimiter implements DiagnosisRateLimiterService {

    static final String MODE = "redis";

    /** GCRA Lua 脚本:KEYS[1]=string key, ARGV[1]=period(ms), ARGV[2]=burst, ARGV[3]=now(ms)。 */
    private static final String GCRA_LUA_SCRIPT =
            "local key = KEYS[1] "
                    + "local period = tonumber(ARGV[1]) "
                    + "local burst = tonumber(ARGV[2]) "
                    + "local now = tonumber(ARGV[3]) "
                    + "local tat = tonumber(redis.call('GET', key) or now) "
                    + "local allow_at = tat - burst * period "
                    + "if now >= allow_at then "
                    + "  local new_tat = math.max(tat, now) + period "
                    + "  redis.call('SET', key, new_tat, 'PX', math.ceil(burst * period + period)) "
                    + "  return 1 "
                    + "end "
                    + "return 0";

    private final DiagnosisAppConfig appConfig;
    private final RedissonClient redissonClient;

    /** Redis 健康标志:eval 成功置 true,异常置 false。Router 据此降级。 */
    private volatile boolean healthy = true;

    public RedisQpmRateLimiter(DiagnosisAppConfig appConfig,
                               @Autowired(required = false)
                                                 RedissonClient redissonClient) {
        this.appConfig = appConfig;
        this.redissonClient = redissonClient;
    }

    @Override
    public boolean tryAcquire() {
        if (redissonClient == null) {
            log.debug("[redis-rate-limiter] redissonClient unavailable, fail-open");
            return true;
        }

        int limit = appConfig.getAgentQpmLimit() == null ? 10 : appConfig.getAgentQpmLimit();
        int windowSeconds = appConfig.getLimitWindowSeconds() == null ? 60 : appConfig.getLimitWindowSeconds();
        if (limit <= 0 || windowSeconds <= 0) {
            log.warn("[redis-rate-limiter] invalid limit={} or window={}, fail-open", limit, windowSeconds);
            return true;
        }

        long windowMs = windowSeconds * 1000L;
        long period = windowMs / limit;
        int burst = appConfig.getLimitGcraBurst() == null ? 5 : appConfig.getLimitGcraBurst();
        long now = System.currentTimeMillis();

        try {
            RScript script = redissonClient.getScript(StringCodec.INSTANCE);
            Object result = script.eval(
                    RScript.Mode.READ_WRITE,
                    GCRA_LUA_SCRIPT,
                    RScript.ReturnType.INTEGER,
                    Collections.<Object>singletonList(globalKey()),
                    String.valueOf(period),
                    String.valueOf(burst),
                    String.valueOf(now));
            boolean acquired = result != null && ((Number) result).longValue() == 1L;
            if (!healthy) {
                // 恢复后重新标记健康,Router 下次可切回 Redis
                healthy = true;
                log.info("[redis-rate-limiter] recovered, healthy=true");
            }
            return acquired;
        } catch (Exception ex) {
            // eval 异常时标记不健康,Router 对同一请求执行本地兜底
            healthy = false;
            log.warn("[redis-rate-limiter] eval failed, mark unhealthy (router will fallback to local). cause={}",
                    ex.getMessage());
            // 返回值会被 Router 丢弃，由本地限流器决定本次是否放行
            return true;
        }

    }

    @Override
    public String mode() {
        return MODE;
    }

    /** Redisson Bean 是否注入。 */
    public boolean isRedisAvailable() {
        return redissonClient != null;
    }

    /** Redis 最近一次 eval 是否成功。Router 据此决定是否降级到本地。 */
    public boolean isHealthy() {
        return healthy;
    }

    private String globalKey() {
        return "diagnosis:limit:"
                + namespacePart(appConfig.getLimitNamespaceApplication(), "observation-ai")
                + ":"
                + namespacePart(appConfig.getLimitNamespaceEnvironment(), "default")
                + ":qpm:global";
    }

    private String namespacePart(String value, String defaultValue) {
        if (value == null || value.trim().isEmpty()) {
            return defaultValue;
        }
        return value.trim().replace(':', '_');
    }
}
