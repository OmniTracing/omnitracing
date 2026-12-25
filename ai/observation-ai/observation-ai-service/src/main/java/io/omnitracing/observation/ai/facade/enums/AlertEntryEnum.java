package io.omnitracing.observation.ai.facade.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * @date 2026/7/3
 * @description 告警推送入口
 */
@AllArgsConstructor
@Getter
public enum AlertEntryEnum {

    KAFKA("Kafka"),
    WEBHOOK("Webhook"),
    ;

    String code;
}
