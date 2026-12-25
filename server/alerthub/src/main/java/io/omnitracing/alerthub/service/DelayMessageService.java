package io.omnitracing.alerthub.service;

import io.omnitracing.alerthub.common.bo.req.DelayMessageReqBO;

/**
 * @create 2024/1/17 17:53
 * @description 延迟消息服务
 */
public interface DelayMessageService {

    /**
     * 添加延迟消息
     *
     * @param delayMessageReqBO
     */
    void push(DelayMessageReqBO delayMessageReqBO);


}
