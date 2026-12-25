package io.omnitracing.observation.ai.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * @date 2026/7/10
 * @description knot的对话账号类型
 */
@Getter
@AllArgsConstructor
public enum KnotChatTypeEnum {

    PERSONAL("personal"),
    TEAM("code"),
    ;

    String code;
}
