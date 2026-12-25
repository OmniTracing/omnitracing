package io.omnitracing.alerthub.common.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * @create 2024/4/3 15:04
 * @description
 */
@Getter
@AllArgsConstructor
public enum CommonConfigCodeEnum {

    TEMPLATE_DOCS_URL_CODE(1,"模版文档url"),
    NOTIFY_TEMPLATE_CODE(2,"通知模版配置"),
    MY_BUSI_GROUP_CODE(3,"我的业务组"),
    NOTIFY_EXAMPLE_TEMPLATE(4, "通知模版例子")
    ;

    Integer code;
    String desc;
}
