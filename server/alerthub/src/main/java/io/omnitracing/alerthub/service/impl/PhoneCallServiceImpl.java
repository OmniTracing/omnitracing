package io.omnitracing.alerthub.service.impl;

import com.alibaba.fastjson.JSON;
import com.google.common.collect.Maps;
import io.omnitracing.alerthub.common.bo.req.PhoneCallReqBO;
import io.omnitracing.alerthub.common.bo.resp.MopsPhoneAlertRespBO;
import io.omnitracing.alerthub.common.bo.resp.phone.PhoneCalledBroadcastRespBO;
import io.omnitracing.alerthub.common.bo.resp.phone.PhoneCalledSingleRespBO;
import io.omnitracing.alerthub.config.ApolloApplicationConfig;
import io.omnitracing.alerthub.service.PhoneCallService;
import io.omnitracing.alerthub.util.http.HttpFluentUtil;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * @date 2026/7/2
 * @description 电话告警服务
 */
@Service
@Slf4j
public class PhoneCallServiceImpl implements PhoneCallService {

    @Autowired
    private ApolloApplicationConfig apolloApplicationConfig;

    @Override
    public PhoneCalledBroadcastRespBO sendBroadcastPhoneCall(List<PhoneCallReqBO> phoneCallReqBOList) {
        if (CollectionUtils.isEmpty(phoneCallReqBOList)) {
            log.warn("sendPhoneCall skipped, phoneCallReqBOList is empty");
            return new PhoneCalledBroadcastRespBO();
        }

        Map<String, PhoneCallReqBO> deduplicatedMap = this.buildDeduplicatedRequest(phoneCallReqBOList);
        Map<String, MopsPhoneAlertRespBO> resultMap = Maps.newHashMapWithExpectedSize(deduplicatedMap.size());

        //针对所有人进行逐个推送
        for (Map.Entry<String, PhoneCallReqBO> entry : deduplicatedMap.entrySet()) {
            String receiver = entry.getKey();
            resultMap.put(receiver, this.sendPhoneCall(entry.getValue()));
        }

        return PhoneCalledBroadcastRespBO.builder()
                .resultMap(resultMap)
                .build();
    }

    @Override
    public PhoneCalledSingleRespBO sendSinglePhoneCall(PhoneCallReqBO phoneCallReqBO) {
        MopsPhoneAlertRespBO phoneAlertRespBO = this.sendPhoneCall(phoneCallReqBO);
        PhoneCalledSingleRespBO phoneCalledSingleRespBO = new PhoneCalledSingleRespBO();
        phoneCalledSingleRespBO.setMopsPhoneAlertRespBO(phoneAlertRespBO);
        phoneCalledSingleRespBO.setReceivers(phoneCallReqBO.getReceiver());
        return phoneCalledSingleRespBO;
    }

    /**
     * 构建电话请求参数
     *
     * @param phoneCallReqBOList
     * @return
     */
    private Map<String, PhoneCallReqBO> buildDeduplicatedRequest(List<PhoneCallReqBO> phoneCallReqBOList) {
        //按 receiver 去重，保留首次出现的请求，保持原始顺序
        Map<String, PhoneCallReqBO> deduplicatedMap = new LinkedHashMap<>(phoneCallReqBOList.size());
        for (PhoneCallReqBO phoneCallReqBO : phoneCallReqBOList) {
            String receiver = phoneCallReqBO.getReceiver();
            if (StringUtils.isBlank(receiver)) {
                continue;
            }
            deduplicatedMap.putIfAbsent(receiver, phoneCallReqBO);
        }
        return deduplicatedMap;
    }

    /**
     * 电话通知-请求第三方接口
     *
     * @param phoneCallReqBO
     * @return
     */
    private MopsPhoneAlertRespBO sendPhoneCall(PhoneCallReqBO phoneCallReqBO) {
        MopsPhoneAlertRespBO result = null;
        try {
            log.info("send phone call to mops, req:{}", phoneCallReqBO);
            result = HttpFluentUtil
                    .post(apolloApplicationConfig.getPhoneCallNotifyUrl())
                    .bodyJson(JSON.toJSONString(phoneCallReqBO))
                    .connectTimeout(30000)
                    .readTimeout(30000)
                    .asObject(MopsPhoneAlertRespBO.class);
        } catch (Exception e) {
            log.error("sendPhoneCall failed, receiver:{}, req:{},error:{}", phoneCallReqBO.getReceiver(), phoneCallReqBO, e);
        }
        return result;
    }

}
