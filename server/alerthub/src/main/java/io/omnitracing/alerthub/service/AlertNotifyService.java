package io.omnitracing.alerthub.service;

import io.omnitracing.alerthub.common.bo.req.AlertNotifyReqBO;
import io.omnitracing.alerthub.common.bo.resp.AlertNotifyRespBO;
import io.omnitracing.alerthub.common.enums.AlertChannelEnum;

import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * @create 2023/12/22 10:40
 * @description 告警通知接口
 */
public interface AlertNotifyService {

    /**
     * 推送告警消息到队列中-异步消费通知
     *
     * @param alertNotifyReqBO
     * @return
     */
    AlertNotifyRespBO pushAlertMsgToQueue(AlertNotifyReqBO alertNotifyReqBO);

    /**
     * 企业微信应用通知
     *
     * @param alertNotifyReqBO
     * @return
     */
    AlertNotifyRespBO sendWechatApplicationMsg(AlertNotifyReqBO alertNotifyReqBO);

    /**
     * 单点语音通知（可传入多个用户名，会排队进行通知）
     * 例如：队列：user1,user2,user3
     * user1通知完后，user2通知，user2通知完后，user3通知。
     * 如果用户没有接收电话，默认会有3次重试机制，若用户点击确认，则整个通知流程中断。
     *
     * @param alertNotifyReqBO
     * @return
     */
    AlertNotifyRespBO sendSinglePhoneCall(AlertNotifyReqBO alertNotifyReqBO) throws IOException;

    /**
     * 广播语音通知
     *
     * @param alertNotifyReqBO
     * @return
     * @throws IOException
     */
    AlertNotifyRespBO sendBroadcastPhoneCall(AlertNotifyReqBO alertNotifyReqBO) throws IOException;

    /**
     * 机器人群聊通知
     *
     * @param alertNotifyReqBO
     * @return
     */
    Map<String,AlertNotifyRespBO> sendRobotBroadcastMsg(AlertNotifyReqBO alertNotifyReqBO);

    /**
     * 机器人私聊通知
     *
     * @param alertNotifyReqBO 告警请求基础对象
     * @return
     */
    AlertNotifyRespBO sendRobotSingleMsg(AlertNotifyReqBO alertNotifyReqBO);

    /**
     * 邮件通知
     *
     * @param alertNotifyReqBO
     * @return
     */
    AlertNotifyRespBO sendEmail(AlertNotifyReqBO alertNotifyReqBO);

    /**
     * 短信通知
     *
     * @param alertNotifyReqBO
     * @return
     */
    AlertNotifyRespBO sendSms(AlertNotifyReqBO alertNotifyReqBO);

}
