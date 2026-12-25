package io.omnitracing.observation.ai.service.diagnosis.client;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.omnitracing.observation.ai.config.DiagnosisAppConfig;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RAtomicLong;
import org.redisson.api.RBlockingQueue;
import org.redisson.api.RQueue;
import org.redisson.api.RScoredSortedSet;
import org.redisson.api.RedissonClient;
import org.redisson.client.codec.LongCodec;
import org.redisson.client.codec.StringCodec;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * Redis 流式 chunk 发布器(基于 Sorted Set 实现,兼容 Redis 4.0 / 集群代理)。
 *
 * <p><b>为何不用 Redis Stream:</b>Stream 是 Redis 5.0 才引入的数据结构,4.0 无该命令。
 * 故改用 Sorted Set + 自增序号实现等价能力:</p>
 *
 * <ul>
 *   <li>写入:{@code INCR} 生成自增 seq → {@code ZADD seq chunkJson} 落 ZSet;</li>
 *   <li>历史/续读:{@code ZRANGEBYSCORE key (lastSeq +inf},按 score 有序;</li>
 *   <li>裁剪:{@code ZREMRANGEBYRANK} 保留最近 maxlen 条;</li>
 *   <li>过期:{@code EXPIRE} TTL 分钟,任务结束后可断线重连续读。</li>
 * </ul>
 *
 * <p><b>score 用 INCR 而非时间戳:</b>集群多节点时钟可能漂移,INCR 返回的连续整数
 * 严格递增且无时钟问题。INCR 的 counter key 与 ZSet key 通过 hash tag {@code {sessionId}}
 * 落同一 slot,标准集群也安全(腾讯云代理模式不强制,但带 tag 更健壮)。</p>
 *
 * <p><b>不降级:</b>Redis 未配置或写入失败时抛异常,由 {@code PersistingStreamHandler.publish}
 * 的 try-catch 捕获后仅 {@code log.warn},不阻断 MySQL 落库与终态——但 SSE 实时推送会中断。</p>
 *
 * @since M2.0 (Story 135358488 模块 F)
 */
@Slf4j
@Service
public class RedisStreamPublisher implements StreamChunkPublisher {

    /**
     * ZSet / counter key 前缀,完整 key 为 {@code prefix + {sessionId} + ":" + turnIndex}。
     */
    public static final String STREAM_KEY_PREFIX = "diagnosis:stream:";
    public static final String STREAM_LIST_KEY_PREFIX = "diagnosis:list:stream:";

    /**
     * counter key 后缀,与 ZSet key 共享 {sessionId} hash tag。
     */
    static final String SEQ_SUFFIX = ":seq";

    /**
     * 通知 LIST key 前缀，写侧 ZADD 后 RPUSH seq，读侧 BLPOP 阻塞等待，避免空轮询。
     */
    static final String NOTIFY_KEY_PREFIX = "diagnosis:notify:";

    private final RedissonClient redissonClient;
    private final DiagnosisAppConfig appConfig;
    private final ObjectMapper objectMapper;

    public RedisStreamPublisher(@Autowired(required = false) RedissonClient redissonClient,
                                DiagnosisAppConfig appConfig,
                                ObjectMapper objectMapper) {
        this.redissonClient = redissonClient;
        this.appConfig = appConfig;
        this.objectMapper = objectMapper;
    }

    @Override
    public void publish(String sessionId, Integer turnIndex, String eventType, String content) {
        if (redissonClient == null) {
            throw new IllegalStateException(
                    "RedissonClient unavailable (diagnosis.redis.address not configured), "
                            + "stream publish disabled. sessionId=" + sessionId);
        }

        String zsetKey = streamKey(sessionId, turnIndex);
        String seqKey = zsetKey + SEQ_SUFFIX;

        // 1) 自增序号(连续整数,无时钟问题;与 ZSet 同 slot)
        RAtomicLong counter = redissonClient.getAtomicLong(seqKey);
        long seq = counter.incrementAndGet();

        // 2) 序列化 chunk 为 JSON
        Map<String, Object> entry = new LinkedHashMap<>(3);
        entry.put("eventType", eventType == null ? "" : eventType);
        entry.put("content", content == null ? "" : content);
        entry.put("ts", System.currentTimeMillis());
        String json = writeJson(entry);

        // 3) 写入 ZSet,score=seq
        RScoredSortedSet<String> zset = redissonClient.getScoredSortedSet(zsetKey, StringCodec.INSTANCE);
        zset.add(seq, json);

        // 4) 裁剪:保留最近 maxlen 条(先判 size,避免元素数≤maxlen 时负索引被 Redis clamp 到 0 误删)
        //    P1-F01 修复:原 removeRangeByRank(0, -(maxlen+1)) 在 size<=maxlen 时会误删最旧 chunk
        int maxlen = appConfig.getStreamMaxlen() == null ? 5000 : appConfig.getStreamMaxlen();
        int size = zset.size();
        if (size > maxlen) {
            // 删除排名 0 ~ (size-maxlen-1) 的元素,即保留最后 maxlen 条
            zset.removeRangeByRank(0, size - maxlen - 1);
        }

        // 5) 刷新 TTL(ZSet + counter)
        int ttlMinutes = appConfig.getStreamTtlMinutes() == null ? 30 : appConfig.getStreamTtlMinutes();
        zset.expire(Duration.ofMinutes(ttlMinutes));
        counter.expire(Duration.ofMinutes(ttlMinutes));

        log.debug("[redis-stream] published, sessionId={}, turnIndex={}, seq={}, eventType={}",
                sessionId, turnIndex, seq, eventType);

        // 6) 通知读侧：RPUSH seq 到通知 LIST，读侧 BLPOP 阻塞等待唤醒
        String notifyListKey = notifyKey(sessionId, turnIndex);
        try {
            RQueue<Long> notifyQueue = redissonClient.getQueue(notifyListKey, LongCodec.INSTANCE);
            notifyQueue.add(seq);
            notifyQueue.expire(Duration.ofMinutes(ttlMinutes));
        } catch (Exception e) {
            // 通知失败不阻断主流程，读侧 5s 超时后 ZRANGEBYSCORE 兜底
            log.debug("[redis-stream] notify RPUSH failed (non-blocking), sessionId={}, seq={}", sessionId, seq);
        }
    }

    @Override
    public void publish(String sessionId, String sseEventContent) {
        RQueue<String> queue = redissonClient.getQueue(listKey(sessionId), StringCodec.INSTANCE);
        queue.add(sseEventContent);
        queue.expire(Duration.ofMinutes(30));
    }

    @Override
    public String blockPoll(String sessionId, int timeoutSecond) {
        RBlockingQueue<String> queue = redissonClient.getBlockingQueue(listKey(sessionId), StringCodec.INSTANCE);
        try {
            return queue.poll(timeoutSecond, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.warn("[redis-stream] blockPoll interrupted, sessionId={}", sessionId);
            return null;
        }
    }

    @Override
    public boolean hasStreamKey(String sessionId) {
        RBlockingQueue<String> queue = redissonClient.getBlockingQueue(listKey(sessionId), StringCodec.INSTANCE);
        return queue.isExists();
    }

    @Override
    public void remove(String sessionId) {
        RQueue<String> queue = redissonClient.getQueue(listKey(sessionId), StringCodec.INSTANCE);
        queue.delete();
    }

    private String writeJson(Map<String, Object> entry) {
        try {
            return objectMapper.writeValueAsString(entry);
        } catch (JsonProcessingException e) {
            // 序列化失败不应发生(fallback 到紧凑拼接,保证不阻断)
            return "{\"eventType\":\"" + entry.get("eventType")
                    + "\",\"content\":\"\",\"ts\":" + entry.get("ts") + "}";
        }
    }

    /**
     * 构造 Redis ZSet key,带 {sessionId} hash tag 保证 counter 与 ZSet 同 slot。
     */
    public static String listKey(String sessionId) {
        return STREAM_LIST_KEY_PREFIX + sessionId;
    }

    /**
     * 构造 Redis ZSet key,带 {sessionId} hash tag 保证 counter 与 ZSet 同 slot。
     */
    public static String streamKey(String sessionId, Integer turnIndex) {
        return STREAM_KEY_PREFIX + "{" + sessionId + "}:" + turnIndex;
    }

    /**
     * 构造通知 LIST key，与 ZSet key 共享 {sessionId} hash tag。
     */
    public static String notifyKey(String sessionId, Integer turnIndex) {
        return NOTIFY_KEY_PREFIX + "{" + sessionId + "}:" + turnIndex;
    }

    /**
     * 删除指定 session+turn 的所有 Redis Key（ZSet + counter + 通知 LIST）。
     * <p>
     * 在读侧收到 complete/error 终结标记后调用，主动释放 Redis 内存，避免依赖 TTL 兜底导致 bigkey 堆积。
     * 注意：客户端断开或超时不调用此方法，由 TTL 兜底以保证断线重连不丢数据。
     * <p>
     * 删除失败仅 log.warn，不抛异常，保证不阻断 SSE 关闭流程。
     */
    public void deleteStream(String sessionId, Integer turnIndex) {
        if (redissonClient == null) {
            return;
        }
        String zsetKey = streamKey(sessionId, turnIndex);
        String seqKey = zsetKey + SEQ_SUFFIX;
        String notifyListKey = notifyKey(sessionId, turnIndex);
        try {
            redissonClient.getScoredSortedSet(zsetKey).delete();
            redissonClient.getAtomicLong(seqKey).delete();
            redissonClient.getQueue(notifyListKey, LongCodec.INSTANCE).delete();
            log.debug("[redis-stream] deleted keys, sessionId={}, turnIndex={}", sessionId, turnIndex);
        } catch (Exception e) {
            log.warn("[redis-stream] delete keys failed (non-blocking), sessionId={}, turnIndex={}, err={}",
                    sessionId, turnIndex, e.toString());
        }
    }
}