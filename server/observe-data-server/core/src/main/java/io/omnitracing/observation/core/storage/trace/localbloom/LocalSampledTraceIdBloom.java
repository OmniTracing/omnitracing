package io.omnitracing.observation.core.storage.trace.localbloom;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.Expiry;
import com.google.common.hash.BloomFilter;
import com.google.common.hash.Funnel;
import io.omnitracing.observation.core.storage.trace.TraceStorage;
import io.omnitracing.observation.core.utils.TimeUtils;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.codec.binary.Hex;
import org.checkerframework.checker.index.qual.NonNegative;
import org.checkerframework.checker.nullness.qual.NonNull;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.SmartLifecycle;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

import javax.annotation.Resource;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.TimeUnit;

import static io.omnitracing.observation.core.utils.TimeUtils.COMPACT_MINUTE_FORMATTER;
import static io.omnitracing.observation.core.utils.TimeUtils.SHANGHAI;


/**
 * @create 2025/12/30 11:50
 * @description TODO
 */
@Component
@Slf4j
public class LocalSampledTraceIdBloom implements SmartLifecycle {
    public static final String SAMPLED_TRACE_ID_LOCAL_BLOOM_KEY_PRE = "s_local_tid_bloom";

    @Resource(name = "STidRBloomRedisson")
    private RedissonClient redissonClient;

    @Value("${sampled.trace.id.local.bloom.cache.minute:60}")
    private Integer cacheMinute = 60;

    @Value("${sampled.trace.id.local.bloom.insertions:120000}")
    private Integer insertions = 120000;

    @Value("${sampled.trace.id.local.bloom.falseProbability:0.00001}")
    private Double falseProbability = 0.00001;

    private Cache<String, BloomFilter<String>> localBloom;

    private volatile boolean running = false;

    static final Funnel<String> TRACE_ID_HEX_FUNNEL = (from, sink) -> sink.putBytes(hexTraceId(from));

    @Override
    public void start() {
        initLocalBloom();
        running = true;
    }

    /**
     * 从redis中获取原先已缓存的bloom
     */
    private void initLocalBloom(){
        localBloom = Caffeine.newBuilder()
                .expireAfter(new Expiry<String, BloomFilter<String>>(){
                    @Override
                    public long expireAfterCreate(@NonNull String key, @NonNull BloomFilter<String> value, long currentTime) {
                        return calcExpireDuration(key).toNanos();
                    }

                    @Override
                    public long expireAfterUpdate(@NonNull String key, @NonNull BloomFilter<String> value, long currentTime, @NonNegative long currentDuration) {
                        return currentDuration;
                    }

                    @Override
                    public long expireAfterRead(@NonNull String key, @NonNull BloomFilter<String> value, long currentTime, @NonNegative long currentDuration) {
                        return currentDuration;
                    }
                })
                .build();

        Map<String, byte[]> storageLocalBloom;
        try {
            storageLocalBloom = redissonClient.getBuckets().get(
                    getLastMinuteTimeKey().stream().map(this::getRedisCacheKey).toArray(String[]::new));
        } catch (Exception e) {
            log.warn("local bloom init skipped (Redis unavailable or empty): {}", e.getMessage());
            return;
        }
        if (CollectionUtils.isEmpty(storageLocalBloom)) {
            log.info("local bloom init: storage bloom empty");
            return;
        }

        storageLocalBloom.forEach((key, value) -> {
            try (ByteArrayInputStream inputStream = new ByteArrayInputStream(value)) {
                BloomFilter<String> fromRdFilter = BloomFilter.readFrom(inputStream, TRACE_ID_HEX_FUNNEL);
                localBloom.put(key.substring(SAMPLED_TRACE_ID_LOCAL_BLOOM_KEY_PRE.length()+1), fromRdFilter);
            } catch (IOException e) {
                log.error("Failed to deserialize BloomFilter from Redis, e:{}", e.getMessage());
            }
        });
        log.info("local bloom init success, storage local bloom size:{}, bloom keys:{}", storageLocalBloom.size(), storageLocalBloom.keySet());
    }

    public boolean checkTraceIdSample(String traceId, Long time) {
        BloomFilter<String> bloomFilter = localBloom.getIfPresent(TimeUtils.getFormatTime(time));
        if (Objects.isNull(bloomFilter)) {
            return false;
        }
        return bloomFilter.mightContain(traceId);
    }

    public boolean contain(Long time){
        String key = TimeUtils.getFormatTime(time);
        boolean res = localBloom.getIfPresent(key) != null;
        log.debug("local bloom contain = {},key = {}", res, key);
        return res;
    }

    /**
     * 缓存最近一小时内的traceId到bloom中
     */
    public void put(String key, List<String> traceIds){
        if (calcExpireDuration(key) == Duration.ZERO){
            log.warn("put key={} to local bloom fail, duration is expired", key);
            return;
        }
        try {
            BloomFilter<String> bloomFilter = localBloom.get(key, k -> BloomFilter.create(TRACE_ID_HEX_FUNNEL, insertions, falseProbability));
            if (Objects.isNull(bloomFilter)){
                log.warn("put key={} to local bloom fail, bloomFilter is null", key);
                return;
            }
            traceIds.forEach(bloomFilter::put);
        }catch (Exception e){
            log.error("get bloom cache and put exception:{}", e.getMessage());
        }
    }

    private List<String> getLastMinuteTimeKey(){
        List<String> result = new ArrayList<>();

        ZonedDateTime nowMinute = ZonedDateTime.now(SHANGHAI)
                .withSecond(0)
                .withNano(0);

        for (int i = 0; i < cacheMinute; i++) {
            ZonedDateTime minute = nowMinute.minusMinutes(i);
            result.add(minute.format(COMPACT_MINUTE_FORMATTER));
        }
        return result;
    }

    public Duration calcExpireDuration(String minuteKey) {
        ZonedDateTime expireAt = LocalDateTime.parse(minuteKey, COMPACT_MINUTE_FORMATTER)
                .atZone(SHANGHAI)
                .plusMinutes(cacheMinute + 1);
        Duration duration = Duration.between(ZonedDateTime.now(SHANGHAI), expireAt);
        return duration.isNegative() ? Duration.ZERO : duration;
    }

    private String getRedisCacheKey(String time){
        return String.format("%s_%s", SAMPLED_TRACE_ID_LOCAL_BLOOM_KEY_PRE, time);
    }

    public static byte[] hexTraceId(String traceId){
        try{
            return Hex.decodeHex(traceId);
        }catch (Exception e){
            log.error("hexTraceId exception:{}", e.getMessage());
            return new byte[]{};
        }
    }


    @Scheduled(cron = "0 * * * * ?")
    public void scheduleSaveToRedis(){
        saveBloomToRedis();
    }


    public void saveBloomToRedis(){
        // 获得锁的进行操作，没获得的直接结束
        RLock rLock = redissonClient.getLock("observe_save_local_bloom_lock");
        try {
            if (!rLock.tryLock(0,30, TimeUnit.SECONDS)){
                return;
            }
            Map<String, BloomFilter<String>> allCache = localBloom.asMap();
            allCache.forEach((key, bloom)-> {
                try(ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {
                    bloom.writeTo(outputStream);
                    redissonClient.getBucket(getRedisCacheKey(key)).setAsync(outputStream.toByteArray(), calcExpireDuration(key));
                }catch (Exception e){
                    log.error("save bloom to redis exception : {}", e.getMessage());
                }
            });
        }catch (Exception e){
            log.error("save bloom to redis, lock exception : {}", e.getMessage());
        }
        rLock.unlock();
    }

    @Override
    public void stop() {
        log.info(" LocalSampledTraceIdBloom stop!");
        running = false;
        // 存储到redisson中
        saveBloomToRedis();
    }

    @Override
    public boolean isRunning() {
        return running;
    }
}