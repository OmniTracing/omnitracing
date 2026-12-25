package io.omnitracing.alerthub.async.event;


import lombok.Data;

/**
 * @create 2024/1/24 19:43
 * @description 企业微信机器人回调事件
 */
@Data
public class WechatRobotCallbackEvent implements Event{

    /**
     * 回调id
     */
    private String callbackId;

    /**
     * 按钮的值
     */
    private String btnValue;

    /**
     * 按钮名称
     */
    private String btnName;

    /**
     * 企业微信用户名
     */
    private String username;

    /**
     * 响应的机器人id
     */
    private String robotId;

    /**
     * 故障id
     */
    private String incidentId;
}
