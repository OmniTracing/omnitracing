package io.omnitracing.alerthub.common.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * @create 2023/12/27 11:31
 * @description
 */
@AllArgsConstructor
@Getter
public enum AlertStrategyStatusEnum {

    WAITING_PUBLISH(1,"待发布"),
    VALID(2,"生效中");

    int code;
    String desc;

}
