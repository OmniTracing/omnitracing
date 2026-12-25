package io.omnitracing.alerthub.common.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * @create 2024/3/20 17:51
 * @description 通知类型
 */
@AllArgsConstructor
@Getter
public enum NotifyTypeEnum {

    FIRST_NOTIFY("首次告警通知"),
    RECOVER_NOTIFY("故障恢复通知"),
    STORM_NOTIFY("告警风暴通知"),
    UPLEVEL_NOTIFY("告警升级通知"),
    CHANGE_RECEIVER_NOTIFY("告警重新指派"),
    AI_ANALYSIS_NOTIFY("ai分析通知"),
    ;

    String desc;
}
