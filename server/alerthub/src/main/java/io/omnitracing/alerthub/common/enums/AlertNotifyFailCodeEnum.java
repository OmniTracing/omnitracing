package io.omnitracing.alerthub.common.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * @create 2024/12/2 16:55
 * @description
 */
@Getter
@AllArgsConstructor
public enum AlertNotifyFailCodeEnum {

    UNKNOWN_ERROR(1,"未知异常"),
    ;

    int code;
    String desc;

}
