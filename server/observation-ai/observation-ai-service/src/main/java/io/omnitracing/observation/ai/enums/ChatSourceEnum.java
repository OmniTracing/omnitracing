package io.omnitracing.observation.ai.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * @date 2026/8/3
 * @description Agent对话来源-枚举
 */
@Getter
@AllArgsConstructor
public enum ChatSourceEnum {

    KAFKA("kafka","kafka数据消费"),
    WEBHOOK("webhook","http接口调用"),
    PAGE_CHAT("page_chat","页面对话"),
    ;

    private final String code;
    private final String desc;
}
