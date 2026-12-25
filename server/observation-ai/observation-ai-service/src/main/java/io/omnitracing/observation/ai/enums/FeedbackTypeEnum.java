package io.omnitracing.observation.ai.enums;

/**
 * 对话反馈类型枚举
 *
 * @date 2026/7/9
 */
public enum FeedbackTypeEnum {

    /** 点赞 */
    LIKE("LIKE", "点赞"),

    /** 点踩 */
    DISLIKE("DISLIKE", "点踩");

    private final String code;
    private final String desc;

    FeedbackTypeEnum(String code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public String getCode() {
        return code;
    }

    public String getDesc() {
        return desc;
    }

    /**
     * 根据 code 解析枚举，非法值返回 null
     *
     * @param code 反馈类型 code
     * @return 对应枚举值，非法时返回 null
     */
    public static FeedbackTypeEnum of(String code) {
        if (code == null) {
            return null;
        }
        for (FeedbackTypeEnum type : values()) {
            if (type.code.equals(code)) {
                return type;
            }
        }
        return null;
    }
}
