package io.omnitracing.alerthub.service;

import io.omnitracing.alerthub.common.bo.req.WeWorkRobotNotifyReqBO;
import io.omnitracing.alerthub.common.bo.resp.AlertNotifyRespBO;

/**
 * @create 2024/1/22 19:55
 * @description 机器人通知
 */
public interface WeWorkRobotNotifyService {

    /**
     * 机器人私聊消息推送
     *
     * @param weWorkRobotNotifyReqBO
     * @return
     */
    AlertNotifyRespBO sendMsg(WeWorkRobotNotifyReqBO weWorkRobotNotifyReqBO);

    /**
     * 机器人群聊消息推送
     *
     * @param weWorkRobotNotifyReqBO
     * @return
     */
    AlertNotifyRespBO sendBroadcastMsg(WeWorkRobotNotifyReqBO weWorkRobotNotifyReqBO);
}
