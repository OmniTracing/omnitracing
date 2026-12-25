package io.omnitracing.observation.ai.enums;

/**
 * 流式事件类型标准命名(对齐 AG-UI 协议)。
 *
 * <p>统一 {@code PersistingStreamHandler} 落库时 {@code event_type} 列的命名风格,
 * 消除大写 AG-UI 名与小写 snake_case 混用问题。</p>
 *
 * <p>命名规则:统一使用 AG-UI 协议的大写事件名,Knot 私有事件(thinking_delta)保持原样大写。</p>
 *
 * @since M2.4 (event_type 标准化)
 */
public enum StreamEventType {

    /** 文本增量(AG-UI TEXT_MESSAGE_CONTENT / Knot text_delta 统一为此)。 */
    TEXT_MESSAGE_CONTENT,

    /** 思考增量(Knot thinking_delta)。 */
    THINKING_DELTA,

    /** 流式错误。 */
    ERROR,

    /** 应用自定义事件(AG-UI CUSTOM)。 */
    CUSTOM,

    /**
     * 流开始(AG-UI RUN_STARTED)。
     */
    RUN_STARTED,

    /** 流正常结束(AG-UI RUN_FINISHED)。 */
    RUN_FINISHED,

    /** 完成标记(onComplete 发布的终结信号)。 */
    COMPLETE
}
