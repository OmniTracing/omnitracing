package io.omnitracing.alerthub.common.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * @date 2025/12/29
 * @description
 */
@AllArgsConstructor
@Getter
public enum AuditStatusEnum {

    SUCCESS(200,"成功"),
    NOT_START_CALL(300,"呼叫未开始"),
    FAILED(500,"失败");

    Integer code;
    String desc;
}
