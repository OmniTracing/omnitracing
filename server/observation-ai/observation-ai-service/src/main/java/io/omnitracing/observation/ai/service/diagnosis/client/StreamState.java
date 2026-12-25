package io.omnitracing.observation.ai.service.diagnosis.client;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * 进程内会话上下文缓存:sessionId → {@link ConversationContext}。
 *
 * <p>用途:cancel 时根据 sessionId 取回 ctx 断流;chat 完成时回填 messageId。</p>
 *
 * <p><b>M1 仅进程内</b>;M2 模块 M(跨实例订阅)与模块 J(跨实例 cancel)将改为 Redis 共享。</p>
 *
 * @since M1.6 (Story 135358488 模块 F)
 */
@Slf4j
@Component
public class StreamState {

    private final ConcurrentMap<String, ConversationContext> cache = new ConcurrentHashMap<>();

    public void put(String sessionId, ConversationContext ctx) {
        cache.put(sessionId, ctx);
    }

    public ConversationContext get(String sessionId) {
        return cache.get(sessionId);
    }

    public ConversationContext remove(String sessionId) {
        return cache.remove(sessionId);
    }

    public int size() {
        return cache.size();
    }
}
