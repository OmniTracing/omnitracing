package io.omnitracing.alerthub.web.controller.req;

import com.alibaba.fastjson.annotation.JSONField;
import lombok.Data;

/**
 * @create 2024/1/24 16:27
 * @description 企业微信机器人回调请求体格式
 */
@Data
public class RobotCallbackReq {

    @JSONField(name = "msg_signature")
    private String msgSignature;

    private String timestamp;

    private String nonce;

    @JSONField(name = "echostr")
    private String echoStr;

    private String body;

    private String robotId;
}
