package io.omnitracing.alerthub.common.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Arrays;

/**
 * @create 2023/12/27 14:27
 * @description
 */
@AllArgsConstructor
@Getter
public enum AlertTemplateStatusEnum {

    WAITING_PUBLISH(1,"待发布"),
    VALID(2,"生效中");

    int code;
    String desc;

    public static AlertTemplateStatusEnum of(int status) {
        return Arrays.stream(AlertTemplateStatusEnum.values()).filter(item->item.getCode()==status).findAny().orElse(null);
    }
}
