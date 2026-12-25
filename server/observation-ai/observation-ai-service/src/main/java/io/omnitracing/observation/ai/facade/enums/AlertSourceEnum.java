package io.omnitracing.observation.ai.facade.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * @date 2026/7/3
 * @description 告警推送来源
 */
@AllArgsConstructor
@Getter
public enum AlertSourceEnum {

    ALERTHUB("alerthub"),
    ;

    String code;
}
