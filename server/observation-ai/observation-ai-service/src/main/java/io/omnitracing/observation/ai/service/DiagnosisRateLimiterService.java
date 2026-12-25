package io.omnitracing.observation.ai.service;

/**
 * 决策内嵌限流器(模块 D 第 4 步)。
 *
 * <p>双实现:</p>
 * <ul>
 *   <li>{@code RedisQpmRateLimiter} — 主实现,基于 Gcra </li>
 *   <li>{@code LocalQpmRateLimiter} — 兜底,JVM 内 Guava RateLimiter 本地限流(多实例时存在超额风险)</li>
 * </ul>
 *
 * <p>由 Apollo {@code diagnosis.limit.mode}(默认 {@code redis})切换,
 * Redis 连接不可用时自动降级到本地实现(在 Redis 实现内部捕获异常 fail-open)。</p>
 *
 * @since M1.4 (Story 135358488 模块 D)
 */
public interface DiagnosisRateLimiterService {

    /**
     * 非阻塞尝试获取一个令牌。
     *
     * @return true=放行,false=限流命中(决策输出 LIMITED)
     */
    boolean tryAcquire();

    /** 当前实现标识,日志/指标用。 */
    String mode();
}