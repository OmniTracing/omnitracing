package io.omnitracing.alerthub.common.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * @create 2024/1/3 10:47
 * @description
 */
@AllArgsConstructor
@Getter
public enum AlertUpgradeTypeEnum {

    NOT_CLOSE(1,"未关闭"),
    NOT_CLOSE_AND_NOT_HANDLING(2,"既未关闭，也未处理");

    Integer code;
    String desc;
}
