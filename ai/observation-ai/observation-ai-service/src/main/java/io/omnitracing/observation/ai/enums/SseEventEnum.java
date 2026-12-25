package io.omnitracing.observation.ai.enums;

/**
 * SSE推送事件类型枚举
 *
 * @date 2026/6/30
 */
public enum SseEventEnum {

    /** 开始 */
    START("start", "开始"),

    /** 状态变更 */
    STATUS("status", "状态变更"),

    /** 消息内容 */
    MESSAGE("message", "消息内容"),

    /** 完成 */
    DONE("done", "完成"),

    /** 错误 */
    ERROR("error", "错误");

    private final String code;
    private final String desc;

    SseEventEnum(String code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public String getCode() {
        return code;
    }

    public String getDesc() {
        return desc;
    }
}
