package io.omnitracing.observation.ai.config;

/**
 * @date 2026/8/3
 * @description OpenTelemetry 常量
 */
public class OpenTelemetryConstants {

    /** 请求来源 */
    public static final String SOURCE = "source";

    /** 对话的 agent 编号 */
    public static final String AGENT_ID = "agent_id";

    /** 对话 ID */
    public static final String CONVERSATION_ID = "conversation_id";

    /** 对话结果（done / failed） */
    public static final String STATUS = "status";

    /** 拦截发生的 Handler 名称 */
    public static final String HANDLER = "handler";

    /** 统一事件类型 */
    public static final String EVENT = "event";

    /** 入口请求事件 */
    public static final String EVENT_REQUEST_IN = "request_in";

    /** Agent 触发事件 */
    public static final String EVENT_TRIGGER = "trigger";

    /** Handler 拦截事件 */
    public static final String EVENT_HANDLER_BLOCK = "handler_block";

    /** Agent 对话开始事件 */
    public static final String EVENT_CHAT_START = "chat_start";

    /** Agent 对话完成事件 */
    public static final String EVENT_CHAT_DONE = "chat_done";

    /** Agent 对话失败事件 */
    public static final String EVENT_CHAT_FAILED = "chat_failed";
}