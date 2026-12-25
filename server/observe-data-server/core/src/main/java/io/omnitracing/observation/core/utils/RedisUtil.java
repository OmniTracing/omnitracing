package io.omnitracing.observation.core.utils;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

/**
 * @create 2025/10/22 20:07
 * @description TODO
 */
@Component
public class RedisUtil {

    @Autowired
    private RedisTemplate<String, Object> redisTemplate;

    /**
     * 设置缓存
     */
    public <T> void set(String key, T value) {
        redisTemplate.opsForValue().set(key, value);
    }

    /**
     * 设置缓存带过期时间
     */
    public <T> void set(String key, T value, long timeout, TimeUnit unit) {
        redisTemplate.opsForValue().set(key, value, timeout, unit);
    }

    /**
     * 获取缓存，带类型安全转换
     */
    @SuppressWarnings("unchecked")
    public <T> Optional<T> get(String key, Class<T> clazz) {
        Object value = redisTemplate.opsForValue().get(key);
        if (clazz.isInstance(value)) {
            return Optional.of((T) value);
        }
        return Optional.empty();
    }

    public <T> List<T> getList(String key, Class<T> elementClass) {
        Object value = redisTemplate.opsForValue().get(key);

        if (value instanceof List) {
            @SuppressWarnings("unchecked")
            List<Object> rawList = (List<Object>) value;

            if (!rawList.isEmpty() && elementClass.isInstance(rawList.get(0))) {
                @SuppressWarnings("unchecked")
                List<T> typedList = (List<T>) rawList;
                return typedList;
            }
        }

        return Collections.emptyList();
    }

    /**
     * 删除缓存
     */
    public Boolean delete(String key) {
        return redisTemplate.delete(key);
    }
}
