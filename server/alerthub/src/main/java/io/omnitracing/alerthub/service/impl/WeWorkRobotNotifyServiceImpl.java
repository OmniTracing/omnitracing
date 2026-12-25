package io.omnitracing.alerthub.service.impl;

import com.alibaba.fastjson.JSON;
import com.google.common.collect.Sets;
import io.omnitracing.alerthub.common.bo.req.WeWorkRobotNotifyReqBO;
import io.omnitracing.alerthub.common.bo.resp.AlertNotifyErrorRespBO;
import io.omnitracing.alerthub.common.bo.resp.AlertNotifyRespBO;
import io.omnitracing.alerthub.common.bo.resp.WeWorkRobotNotifyRespBO;
import io.omnitracing.alerthub.common.enums.AlertChannelEnum;
import io.omnitracing.alerthub.config.ApolloApplicationConfig;
import io.omnitracing.alerthub.service.WeWorkRobotNotifyService;
import io.omnitracing.alerthub.util.AssertUtils;
import io.omnitracing.alerthub.util.http.HttpFluentUtil;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.Map;

/**
 * @create 2024/1/22 19:59
 * @description 企业微信机器人消息服务
 */
@Service
@Slf4j
public class WeWorkRobotNotifyServiceImpl implements WeWorkRobotNotifyService {


    @Autowired
    private ApolloApplicationConfig apolloApplicationConfig;

    @Override
    public AlertNotifyRespBO sendMsg(WeWorkRobotNotifyReqBO weWorkRobotNotifyReqBO) {
        Map<String,String> robotNotifyUrlMap = apolloApplicationConfig.getRobotNotifyUrlMap();
        if (StringUtils.isBlank(weWorkRobotNotifyReqBO.getWebHookUrl())) {
            //如果没有严重程度字段，走P2机器人兜底
            String webhookUrl = robotNotifyUrlMap.getOrDefault(weWorkRobotNotifyReqBO.getSeverity(),apolloApplicationConfig.getDefaultRobotNotifyUrl());
            weWorkRobotNotifyReqBO.setWebHookUrl(webhookUrl);
        }
        return sendRobotMsg(weWorkRobotNotifyReqBO,AlertChannelEnum.SINGLE_WECHAT);
    }

    @Override
    public AlertNotifyRespBO sendBroadcastMsg(WeWorkRobotNotifyReqBO weWorkRobotNotifyReqBO) {
        AssertUtils.isNotBlank(weWorkRobotNotifyReqBO.getWebHookUrl(), "群聊机器人为webHook地址不能为空");
        return sendRobotMsg(weWorkRobotNotifyReqBO,AlertChannelEnum.GROUP_WECHAT_ROBOT);
    }

    /**
     * 发送机器人消息
     */
    private AlertNotifyRespBO sendRobotMsg(WeWorkRobotNotifyReqBO weWorkRobotNotifyReqBO,AlertChannelEnum alertChannelEnum) {
        log.info("requestBO is {}", JSON.toJSONString(weWorkRobotNotifyReqBO));
        String responseStr = null;
        try {
            responseStr = HttpFluentUtil.post(weWorkRobotNotifyReqBO.getWebHookUrl())
                    .bodyJson(JSON.toJSONString(weWorkRobotNotifyReqBO))
                    .asString();
        } catch (Exception e) {
            log.error("sendRobotMsg error is ", e);
        }
        WeWorkRobotNotifyRespBO resp = JSON.parseObject(responseStr, WeWorkRobotNotifyRespBO.class);
        if(resp.isSuccess()) {
            return AlertNotifyRespBO.success();
        }
        log.error("send robot notify error:{},chatId:{}", responseStr,weWorkRobotNotifyReqBO.getChatId());
        AlertNotifyErrorRespBO alertNotifyErrorRespBO = new AlertNotifyErrorRespBO();
        alertNotifyErrorRespBO.setAlertErrorCode(String.valueOf(resp.getErrCode()));
        alertNotifyErrorRespBO.setAlertChannel(alertChannelEnum.getCode());
        alertNotifyErrorRespBO.setFailReceivers(Arrays.asList(weWorkRobotNotifyReqBO.getChatId().split("\\|")));
        return AlertNotifyRespBO.fail(alertNotifyErrorRespBO);
    }


}
