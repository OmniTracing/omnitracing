package io.omnitracing.flink.jaeger.trace.processor.cache;

import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;

import java.util.concurrent.TimeUnit;

/**
 * @date 2026/8/11
 * @description 拓扑缓存管理器
 */
public class TopologyCacheManager {

    public static final Cache<String, Long> APP_VERTEX_CACHE = CacheBuilder.newBuilder()
            .maximumSize(5000)
            .recordStats()
            .expireAfterWrite(1, TimeUnit.HOURS) // 缓存过期时间
            .build();

    public static final Cache<String, Long> APP_EDGE_CACHE = CacheBuilder.newBuilder()
            .maximumSize(5000)
            .recordStats()
            .expireAfterWrite(1, TimeUnit.HOURS) // 缓存过期时间
            .build();

    public static final Cache<String, Long> API_ENDPOINT_VERTEX_CACHE = CacheBuilder.newBuilder()
            .maximumSize(5000)
            .recordStats()
            .expireAfterWrite(1, TimeUnit.HOURS) // 缓存过期时间
            .build();

    public static final Cache<String, Long> API_ENDPOINT_EDGE_CACHE = CacheBuilder.newBuilder()
            .maximumSize(5000)
            .recordStats()
            .expireAfterWrite(1, TimeUnit.HOURS) // 缓存过期时间
            .build();
}
