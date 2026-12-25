package io.omnitracing.alerthub.common.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * @create 2024/1/18 11:10
 * @description
 */
@AllArgsConstructor
@Getter
public enum DelayMessageTypeEnum {

    ALERT_UPGRADE_NOTIFY(1,"告警升级通知"),
    ALERT_RETRY_NOTIFY(2,"告警通知重试"),
    ;

    Integer code;
    String desc;
}
