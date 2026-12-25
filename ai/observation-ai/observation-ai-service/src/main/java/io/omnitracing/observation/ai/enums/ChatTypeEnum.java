package io.omnitracing.observation.ai.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * @date 2026/7/9
 * @description 对话类型枚举
 */
@Getter
@AllArgsConstructor
public enum ChatTypeEnum {

    VIEW_RESULT("VIEW_RESULT","报告查看"),
    ATTACH_STREAM("ATTACH_STREAM","对接实时流"),
    NORMAL_CHAT("NORMAL_CHAT","常规对话")
    ;
    String code;
    String desc;

    public static ChatTypeEnum getByCode(String code) {
        for (ChatTypeEnum chatTypeEnum : ChatTypeEnum.values()) {
            if (chatTypeEnum.getCode().equals(code)) {
                return chatTypeEnum;
            }
        }
        return null;
    }
}
