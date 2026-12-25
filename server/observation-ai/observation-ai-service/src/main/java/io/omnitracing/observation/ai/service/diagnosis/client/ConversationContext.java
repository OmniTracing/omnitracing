package io.omnitracing.observation.ai.service.diagnosis.client;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * Knot 对话上下文,贯穿 newConversation → chat / chatWithResume → cancel 全生命周期。
 *
 * @since M1.6 (Story 135358488 模块 F)
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ConversationContext implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 对话模式枚举(对齐 Python SDK 内部 {@code _last_chat_mode})。
     * <ul>
     *   <li>{@link #CHAT} — {@code chat()} 默认模式;取消时直接断 SSE</li>
     *   <li>{@link #RESUME} — {@code chatWithResume()} 断点续传模式;取消时 POST /chat/cancel</li>
     * </ul>
     */
    public enum ChatMode {CHAT, RESUME}

    /**
     * 本地生成的会话 UUID(diagnosis_session.conversation_id)。
     */
    private String conversationId;

    /**
     * Knot 远端返回的最新 message_id(首次为 null,chat 完成后回填)。
     */
    private String messageId;

    /**
     * Knot Agent ID(diagnosis.agent.id)。
     */
    private String agentId;

    /**
     * 模型名(diagnosis.agent.default-model)。
     */
    private String model;

    /**
     * 是否为新会话(对齐 Python SDK 的 {@code is_new_session})。
     * <p>首次 chat 时为 true,请求体携带 {@code new_session=true};
     * chat 完成后置 false,后续追问复用同一 conversationId。</p>
     */
    private boolean newSession;

    /**
     * 当前对话模式(由 {@link KnotAgentClient} 内部维护)。
     * <p>业务方只读。cancel 取消时会按此模式选择策略。</p>
     */
    private ChatMode chatMode;

    /**
     * 是否开启联网搜索(对齐 Python SDK {@code ChatRequest.enable_web_search})。
     * <p>null 表示不指定(由智能体配置决定)。</p>
     */
    private Boolean enableWebSearch;

    /**
     * 采样温度 [0,1](对齐 Python SDK {@code ChatRequest.temperature})。
     * <p>null 表示不指定(由智能体配置决定)。</p>
     */
    private Double temperature;

    /**
     * AG-UI 扩展参数(对齐 Python SDK {@code ChatRequest.chat_extra})。
     * <p>可设置 {@code agentClientUuid} / {@code attachedImages} / {@code extraHeaders} /
     * {@code backgroundKnowledge} 四个子字段,null 表示不携带。</p>
     */
    private ChatExtra chatExtra;

    /**
     * 知识库内容
     */
    private String backgroundKnowledge;

    /**
     * 对话用户
     */
    private String chatUser;


}
