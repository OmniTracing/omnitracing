package io.omnitracing.alerthub.service;

import io.omnitracing.alerthub.common.bo.req.WeWorkApplicationNotifyReqBO;
import io.omnitracing.alerthub.common.bo.resp.AlertNotifyRespBO;

/**
 * @create 2024/10/11 16:43
 * @description 企业微信应用service
 */
public interface WeWorkApplicationNotifyService {

    /**
     * 发送消息进行通知
     *
     * @param weWorkApplicationNotifyReqBO
     * @return
     */
    AlertNotifyRespBO sendMsg(WeWorkApplicationNotifyReqBO weWorkApplicationNotifyReqBO);
}
