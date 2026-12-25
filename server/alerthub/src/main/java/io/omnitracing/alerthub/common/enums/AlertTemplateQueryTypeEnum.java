package io.omnitracing.alerthub.common.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * @create 2024/3/18 17:22
 * @description
 */
@AllArgsConstructor
@Getter
public enum AlertTemplateQueryTypeEnum {

    ALL(1,"全部查询"),
    MY_CREATE(2,"查询我自己的");

    Integer code;
    String desc;
}
