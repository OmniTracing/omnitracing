package io.omnitracing.alerthub.common.enums;

import io.omnitracing.alerthub.web.controller.resp.SelectionItemVO;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * @create 2023/12/22 10:46
 * @description 告警渠道枚举
 */
@Getter
@AllArgsConstructor
public enum AlertChannelEnum {

    SINGLE_SMS(2, "短信"),
    SINGLE_MAIL(3, "邮件"),
    SINGLE_WECHAT(4, "企微私聊机器人"),
    SINGLE_TELEPHONE(5,"语音(单点模式)"),
    SINGLE_WECHAT_APPLICATION(6,"企业微信应用"),

    GROUP_WECHAT_ROBOT(11, "企微群机器人"),
    BROADCAST_TELEPHONE(12,"语音(广播模式)"),

    ;

    Integer code;
    String desc;

    public static AlertChannelEnum match(Integer code) {
        Optional<AlertChannelEnum> optional = Arrays.stream(AlertChannelEnum.values()).filter(item -> item.getCode().equals(code)).findFirst();
        return optional.isPresent() ? optional.get() : null;
    }

    public static List<SelectionItemVO> getSingleChannels() {
        return Stream.of(SINGLE_WECHAT, SINGLE_MAIL, SINGLE_TELEPHONE,BROADCAST_TELEPHONE, SINGLE_SMS, SINGLE_WECHAT_APPLICATION)
                .map(value -> new SelectionItemVO(value.getDesc(), value.getCode()))
                .collect(Collectors.toList());
    }

    public static List<SelectionItemVO> getGroupChannels() {
        return Stream.of(GROUP_WECHAT_ROBOT)
                .map(value -> new SelectionItemVO(value.getDesc(), value.getCode()))
                .collect(Collectors.toList());
    }

}
