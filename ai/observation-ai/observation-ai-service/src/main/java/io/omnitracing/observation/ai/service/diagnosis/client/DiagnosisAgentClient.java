package io.omnitracing.observation.ai.service.diagnosis.client;

/**
 * Knot Agent 客户端协议(对齐 Knot Python SDK)。
 *
 * @since M1.6 (Story 135358488 模块 F)
 */
public interface DiagnosisAgentClient {

    /**
     * 新建对话上下文(本地生成 conversationId,标记 {@code newSession=true})。
     * <p>不实际调用 Knot newConversation 接口,仅生成本地 UUID;
     * 真实远端会话 ID 在首次 chat 后由 Knot 返回并回填。</p>
     */
    ConversationContext newConversation(String agentId);

    /**
     * 复用已有会话(对齐 Python SDK {@code resume_conversation})。
     * <p>不标记 newSession,直接在已有 conversationId 上下文上继续对话。</p>
     *
     * @param agentId        Knot Agent ID
     * @param conversationId 已有会话 ID
     */
    ConversationContext resumeConversation(String agentId, String conversationId);

    /**
     * 清理当前会话上下文(对齐 Python SDK {@code Conversation.clear()})。
     * <p>重置 conversationId 为新的本地 UUID,并标记 {@code newSession=true}。</p>
     */
    void clearConversation(ConversationContext ctx);

    /**
     * 同步阻塞 chat(chat 模式,断连 cancel),通过 handler 回调流式事件。
     *
     * <p>调用方(模块 F AgentRuntimeService)在 {@code diagnosis-agent-runner} 线程池内调用,
     * 本方法会阻塞直到流结束(完成/出错/超时/取消)。</p>
     *
     * <p>取消时直接关闭 SSE 连接,服务端同步停止大模型推理,不再消耗 token。</p>
     *
     * @param ctx     对话上下文(newConversation / resumeConversation 产出)
     * @param message 对话内容
     * @param handler 流式回调
     */
    void chat(ConversationContext ctx, String message, AgentStreamHandler handler);

    /**
     * 取消进行中的对话。
     *
     * <p>按对话模式自动选策略:</p>
     * <ul>
     *   <li>chat 模式:关闭 SSE 连接,服务端同步停止</li>
     *   <li>chatWithResume 模式:POST {@code /chat/cancel} 通知服务端停止</li>
     * </ul>
     *
     * @param ctx 对话上下文
     */
    void cancel(ConversationContext ctx);

    /**
     * 评价助手回复(业务自定能力,Python SDK 无对应能力)。
     *
     * @param messageId Knot message_id
     * @param score     5=赞 / 1=踩
     * @param comment   评价文本(可空)
     */
    default void rateAssistant(String messageId, int score, String comment) {
    }
}
