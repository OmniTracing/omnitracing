package io.omnitracing.observation.core.storage.trace;

import io.omnitracing.observation.core.storage.trace.localbloom.LocalSampledTraceIdBloom;
import io.omnitracing.observation.core.utils.TimeUtils;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.codec.binary.Hex;
import org.redisson.api.RBloomFilter;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * @create 2025/12/29 16:35
 * @description TODO
 */
@Service
@Slf4j
public class SampledTraceIdBloomStorage{

    private static final SecureRandom RANDOM = new SecureRandom();

    private static final String SAMPLED_TRACE_ID_BLOOM_KEY_PRE = "s_tid_bloom";

    @Resource(name = "STidRBloomRedisson")
    private RedissonClient redissonClient;

    @Autowired
    private LocalSampledTraceIdBloom localSampledTraceIdBloom;

    public boolean checkTraceIdSample(String traceId, Long time) {
        if (localSampledTraceIdBloom.contain(time)) {
            return localSampledTraceIdBloom.checkTraceIdSample(traceId, time);
        }
        try{
            return redissonClient.getBloomFilter(getMinutesKey(time)).contains(traceId);
        }catch (Exception e){
            log.error("redisson client check sampled traceId exception, e:{}", e.getMessage(), e);
        }
        return false;
    }

    public String getMinutesKey(long time) {
        return String.format("%s_%s", SAMPLED_TRACE_ID_BLOOM_KEY_PRE, TimeUtils.getFormatTime(time));
    }

}
