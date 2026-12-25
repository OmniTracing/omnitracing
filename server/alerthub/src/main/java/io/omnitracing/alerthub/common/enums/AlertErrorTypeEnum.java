package io.omnitracing.alerthub.common.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * @create 2024/3/18 20:59
 * @description
 */
@Getter
@AllArgsConstructor
public enum AlertErrorTypeEnum {

    HTTP_ERROR(1,"http异常"),
    DUBBO_ERROR(2,"dubbo异常"),
    MYBATIS_ERROR(3,"mybatis异常"),
    KAFKA_ERROR(4,"kafka异常"),
    JVM_ERROR(5,"jvm异常"),
    LOG_ERROR(6,"日志异常");

    int code;
    String desc;
}
