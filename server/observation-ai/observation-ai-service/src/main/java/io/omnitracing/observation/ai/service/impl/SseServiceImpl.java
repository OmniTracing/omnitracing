package io.omnitracing.observation.ai.service.impl;

import io.omnitracing.observation.ai.service.SseService;
import io.omnitracing.observation.ai.utils.AssertUtils;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.apache.http.HttpResponse;
import org.springframework.http.HttpRequest;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;

/**
 * SSE推送服务实现
 * 管理每个会话的SSE连接，支持多个前端同时连接同一会话，广播推送
 *
 * @date 2026/6/30
 */
@Slf4j
@Service
public class SseServiceImpl implements SseService {

    private final Map<String, SseEmitterWrapper> sessionEmitters = new ConcurrentHashMap<>();

    /**
     * SSE连接超时时间：30分钟
     */
    private static final long TIMEOUT = 30 * 60 * 1000L;

    @Override
    public SseEmitter createEmitter(String sessionId, HttpServletResponse response) {
        //todo 线程安全问题 加锁
        SseEmitterWrapper sseEmitterWrapper = sessionEmitters.get(sessionId);
        if (sseEmitterWrapper != null) {
            return sseEmitterWrapper.getEmitter();
        }

        SseEmitter emitter = new SseEmitter(TIMEOUT);
        // 连接完成/超时/异常时自动清理
        emitter.onCompletion(() -> {
            log.info("emitter onCompletion");
            removeEmitter(sessionId);
        });
        emitter.onTimeout(() -> {
            log.info("emitter onTimeout");
            removeEmitter(sessionId);
        });
        emitter.onError(e -> {
            log.error("SSE连接异常, sessionId={}", sessionId, e);
            removeEmitter(sessionId);
        });

        this.setHttpRespDefaultHeaders(response);
        sseEmitterWrapper = SseEmitterWrapper.builder()
                .emitter(emitter)
                .response(response)
                .build();

        sessionEmitters.put(sessionId, sseEmitterWrapper);
        log.info("SSE连接建立成功, sessionId={}, 当前连接数={}", sessionId, sessionEmitters.size());

        // 立即发送一个初始 comment 事件，触发 Tomcat 提前 flush 响应头 + 首个 chunk，
        // 避免部分代理/客户端在收到第一个 data 之前一直不返回。
        try {
            emitter.send(SseEmitter.event().comment("connected"));
            response.flushBuffer();
        } catch (IOException e) {
            log.warn("send initial sse comment failed, sessionId={}", sessionId, e);
        }

        return emitter;
    }

    @Override
    public void sendToSession(String sessionId, String eventName, Object data) {
        SseEmitterWrapper sseEmitterWrapper = sessionEmitters.get(sessionId);
        AssertUtils.notNull(sseEmitterWrapper, "SSE连接已关闭, sessionId=" + sessionId);

        SseEmitter emitter = sseEmitterWrapper.getEmitter();
        AssertUtils.notNull(emitter,"SSE连接已关闭, sessionId=" + sessionId);

        try {
            emitter.send(SseEmitter.event().name(eventName).data(data));
            this.flushResponseBuffer(sseEmitterWrapper.getResponse());
        } catch (Exception e) {
            log.error("发送SSE消息失败, sessionId={}", sessionId, e);
            removeEmitter(sessionId);
        }
    }

    @Override
    public void complete(String sessionId) {
        SseEmitterWrapper sseEmitterWrapper = sessionEmitters.get(sessionId);
        if (sseEmitterWrapper == null) {
            return;
        }
        removeEmitter(sessionId);
    }

    /**
     * 从连接池中移除指定 emitter
     */
    private void removeEmitter(String sessionId) {
        SseEmitterWrapper sseEmitterWrapper = sessionEmitters.get(sessionId);
        if (sseEmitterWrapper == null) {
            return;
        }

        //释放sseEmitter资源
        SseEmitter sseEmitter = sseEmitterWrapper.getEmitter();
        HttpServletResponse response = sseEmitterWrapper.getResponse();
        if (sseEmitter != null) {
            sseEmitter.complete();
        }

        //释放response资源
        if (response != null && !response.isCommitted()) {
            try {
                response.flushBuffer();
            } catch (Exception e) {
                log.warn("flush response buffer failed");
            }
        }

        sessionEmitters.remove(sessionId);
    }

    /**
     * 设置http响应默认头
     *
     * @param response
     */
    private void setHttpRespDefaultHeaders(HttpServletResponse response) {
        response.setContentType(MediaType.TEXT_EVENT_STREAM_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setHeader("Cache-Control", "no-cache, no-store, must-revalidate");
        response.setHeader("Pragma", "no-cache");
        response.setHeader("Connection", "keep-alive");
        // Nginx 专用：禁止 proxy_buffering
        response.setHeader("X-Accel-Buffering", "no");
    }

    /**
     * 强制将 Tomcat 响应缓冲区的数据冲到 socket。
     * <p>
     * SseEmitter.send() 只是把字节写到 ServletOutputStream，真正发送到客户端需要 flush。
     * 如果不调用，默认要等 8KB buffer 写满才会触发 flush，表现为前端看到一次性返回。
     * </p>
     */
    private void flushResponseBuffer(HttpServletResponse response) {
        if (response == null) {
            log.info("flush empty");
            return;
        }
        try {
            response.flushBuffer();
        } catch (IllegalStateException ise) {
            // response 已提交或已关闭，忽略即可
            log.error("flushBuffer 失败（response 已关闭）: {}", ise.getMessage());
        } catch (IOException ioe) {
            // 连接可能已断开，记 warn 但不抛出
            log.error("flushBuffer IO 异常: {}", ioe.getMessage());
        } catch (Exception e) {
            log.error("flushBuffer 未知异常", e);
        }
    }

    @Data
    @Builder
    private static class SseEmitterWrapper {
        private SseEmitter emitter;
        private HttpServletResponse response;
    }
}