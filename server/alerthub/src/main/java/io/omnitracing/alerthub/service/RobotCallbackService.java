package io.omnitracing.alerthub.service;

import io.omnitracing.alerthub.web.controller.req.RobotCallbackReq;


/**
 * @create 2024/1/24 16:18
 * @description 机器人回调处理
 */
public interface RobotCallbackService {


    /**
     * 企业微信机器人回调业务处理
     *
     * @param robotCallbackReq
     */
    void callBackHandle(RobotCallbackReq robotCallbackReq);

    /**
     * 企业微信机器人回调校验
     *
     * @return
     */
    String callBackVerify(RobotCallbackReq robotCallbackReq);
}
