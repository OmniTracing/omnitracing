package io.omnitracing.observation.ai.service.diagnosis.client;

/**
 * 流式 chunk 发布器抽象。
 *
 * <p>用于把 Agent 返回的实时 chunk 推送到消费端。当前可用控制台实现模拟,
 * 后续可替换为 Redis Pub/Sub、SSE 等跨节点方案。</p>
 *
 * @since M1.6 (Story 135358488 模块 F)
 */
public interface StreamChunkPublisher {

    /**
     * 发布一个流式 chunk。
     *
     * @param sessionId 会话 ID
     * @param turnIndex 轮次索引
     * @param eventType 事件类型,如 text_delta / thinking_delta / error
     * @param content   chunk 内容
     */
    void publish(String sessionId, Integer turnIndex, String eventType, String content);

    /**
     * 发布一个流式事件
     *
     * @param sessionId
     * @param sseEventContent
     */
    void publish(String sessionId,String sseEventContent);

    /**
     * 读取流式sse数据
     *
     * @param sessionId
     * @param timeoutSecond
     */
    String blockPoll(String sessionId,int timeoutSecond);

    /**
     * 判断是否存在流式sse数据
     *
     * @param sessionId
     * @return
     */
    boolean hasStreamKey(String sessionId);

    /**
     * 移除流式sse数据
     *
     * @param sessionId
     */
    void remove(String sessionId);
}
