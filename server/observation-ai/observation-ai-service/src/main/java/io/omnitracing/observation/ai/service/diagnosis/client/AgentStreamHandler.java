package io.omnitracing.observation.ai.service.diagnosis.client;

import io.omnitracing.observation.ai.dto.chat.KnotSseEventObj;
import lombok.extern.slf4j.Slf4j;

/**
 * Agent 流式事件回调。由 {@code DiagnosisAgentClient.chat()} 在收到 SSE 事件时驱动。
 *
 * @since M1.6 (Story 135358488 模块 F)
 */
public interface AgentStreamHandler {

    /**
     * 流式错误(网络/5xx/超时)。
     */
    default void onError(Throwable error) {
    }

    /**
     * 流正常结束,lastMessageId 为 Knot 返回的最新消息 ID(可空)。
     */
    default void onComplete(KnotSseEventObj knotSseEventObj) {
    }

    /**
     * 开始回调
     *
     * @param knotSseEventObj
     */
    default void onStart(KnotSseEventObj knotSseEventObj) {
    }

    ;


    /**
     * 事件回调
     *
     * @param knotSseEventObj
     */
    default void onEventCallBack(KnotSseEventObj knotSseEventObj) {
    }

    ;
}
