import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import com.google.common.cache.CacheStats;

import java.util.concurrent.TimeUnit;

/**
 * @date 2025/5/7
 * @description 缓存工具
 */
public class CacheUtil {

    private static final Cache<String, String> CACHE = CacheBuilder.newBuilder()
            .maximumSize(100)
            .recordStats()
            .expireAfterWrite(5, TimeUnit.SECONDS) // 缓存过期时间
            .build();

    public static String getFromCache(String key) {
        return CACHE.getIfPresent(key);
    }

    public static void putToCache(String key, String value) {
        CACHE.put(key, value);
    }

    public static long getCacheSize() {
        return CACHE.size();
    }

    public static CacheStats getCacheStats() {
        return CACHE.stats();
    }
}
