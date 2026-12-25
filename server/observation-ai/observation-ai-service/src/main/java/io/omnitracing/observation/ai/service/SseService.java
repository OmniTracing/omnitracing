package io.omnitracing.observation.ai.service;

import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import javax.servlet.http.HttpServletResponse;

/**
 * SSE推送服务接口
 *
 * @date 2026/6/30
 */
public interface SseService {

    /**
     * 创建SSE连接
     *
     * @param sessionId 会话ID
     * @param response 响应
     */
    SseEmitter createEmitter(String sessionId, HttpServletResponse response);

    /**
     * 向指定会话发送消息
     */
    void sendToSession(String sessionId, String eventName, Object data);

    /**
     * 完成会话
     *
     * @param sessionId
     */
    void complete(String sessionId);
}
