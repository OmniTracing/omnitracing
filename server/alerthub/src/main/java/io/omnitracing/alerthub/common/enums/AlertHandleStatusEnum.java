package io.omnitracing.alerthub.common.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * @create 2023/12/28 19:59
 * @description
 */
@Getter
@AllArgsConstructor
public enum AlertHandleStatusEnum {

    WAIT_CHECK(1,"待确认"),
    HANDLING(2,"处理中"),
    SHIELD(3,"已屏蔽"),
    CLOSE(4,"已关闭");

    Integer code;
    String desc;


}
