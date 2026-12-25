package io.omnitracing.alerthub.common.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * @create 2024/1/30 14:22
 * @description
 */
@AllArgsConstructor
@Getter
public enum AuditSourceEnum {

    /**
     * 超时未恢复，系统自动关闭故障
     */
    AUTORSLV("autorslv"),

    /**
     * 关联告警恢复，系统自动关闭故障
     */
    EVENT("event"),

    /**
     * 控制台或 API
     */
    CONSOLE("console"),

    /**
     * 企微消息关闭
     */
    CARD("card"),

    /**
     * 企微消息关闭
     */
    WCARD("wcard"),
    ;

    String name;

}
