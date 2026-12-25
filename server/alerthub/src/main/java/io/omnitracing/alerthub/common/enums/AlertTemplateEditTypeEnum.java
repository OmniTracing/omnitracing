package io.omnitracing.alerthub.common.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * @date 2026/2/27
 * @description
 */
@AllArgsConstructor
@Getter
public enum AlertTemplateEditTypeEnum {

    RULE(0,"手工脚本编写"),
    VISUALIZATION(1,"可视化生成"),
    ;

    Integer code;
    String desc;
}
