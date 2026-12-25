package io.omnitracing.alerthub.service;

import io.omnitracing.alerthub.common.bo.req.PhoneCallReqBO;
import io.omnitracing.alerthub.common.bo.resp.phone.PhoneCalledBroadcastRespBO;
import io.omnitracing.alerthub.common.bo.resp.phone.PhoneCalledSingleRespBO;

import java.util.List;

/**
 * @date 2026/7/2
 * @description 电话通知服务
 */
public interface PhoneCallService {


    /**
     * 批量发送电话告警通知
     *
     * @param phoneCallReqBOList
     * @return
     */
    PhoneCalledBroadcastRespBO sendBroadcastPhoneCall(List<PhoneCallReqBO> phoneCallReqBOList);

    /**
     * 发送单个电话告警通知
     *
     * @param phoneCallReqBO
     * @return
     */
    PhoneCalledSingleRespBO sendSinglePhoneCall(PhoneCallReqBO phoneCallReqBO);
}
