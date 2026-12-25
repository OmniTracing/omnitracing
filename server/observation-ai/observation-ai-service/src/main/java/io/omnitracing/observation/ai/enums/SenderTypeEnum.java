package io.omnitracing.observation.ai.enums;

/**
 * 消息发送者类型枚举
 *
 * @date 2026/6/30
 */
public enum SenderTypeEnum {

    /** 用户 */
    USER("USER", "用户"),

    /** AI */
    AI("AI", "AI");

    private final String code;
    private final String desc;

    SenderTypeEnum(String code, String desc) {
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
