package io.omnitracing.alerthub.service.impl;

import com.alibaba.fastjson.JSON;
import com.google.common.collect.Lists;
import io.omnitracing.alerthub.common.bo.req.*;
import io.omnitracing.alerthub.common.bo.resp.AlertNotifyErrorRespBO;
import io.omnitracing.alerthub.common.bo.resp.AlertNotifyRespBO;
import io.omnitracing.alerthub.common.bo.resp.MopsPhoneAlertRespBO;
import io.omnitracing.alerthub.common.bo.resp.phone.PhoneCalledBroadcastRespBO;
import io.omnitracing.alerthub.common.bo.resp.phone.PhoneCalledSingleRespBO;
import io.omnitracing.alerthub.common.constants.AlertDispatcherConstants;
import io.omnitracing.alerthub.common.constants.AlertHubEnvConstants;
import io.omnitracing.alerthub.common.enums.AlertChannelEnum;
import io.omnitracing.alerthub.common.enums.AlertSendResultEnum;
import io.omnitracing.alerthub.config.ApolloApplicationConfig;
import io.omnitracing.alerthub.config.KafkaTopicConfig;
import io.omnitracing.alerthub.repository.domain.UserPO;
import io.omnitracing.alerthub.service.*;
import io.omnitracing.alerthub.notify.NotificationChannelRegistry;
import io.omnitracing.alerthub.notify.plugin.SmtpEmailChannelPlugin;
import io.omnitracing.alerthub.notify.plugin.WebhookChannelPlugin;
import io.omnitracing.alerthub.notify.spi.NotificationChannelPlugin;
import io.omnitracing.alerthub.util.AssertUtils;
import io.omnitracing.alerthub.util.JsonUtils;
import io.omnitracing.alerthub.web.controller.req.DispatchStepsConfig;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Service;
import org.springframework.util.concurrent.ListenableFuture;
import org.springframework.util.concurrent.ListenableFutureCallback;

import java.io.IOException;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.*;
import java.util.stream.Collectors;

/**
 * @create 2023/12/22 10:45
 * @description 告警通知service实现类
 */
@Service
@Slf4j
public class AlertNotifyServiceImpl implements AlertNotifyService {

    /*
     * Delivery goes through the pluggable channel SPI (ADR-0004) instead of Dubbo facades to
     * an internal messaging gateway. Resolved by name through the registry rather than by
     * type: several NotificationChannelPlugin beans exist (email/sms/webhook/log), so a
     * by-type injection would be ambiguous.
     */
    @Autowired
    private NotificationChannelRegistry notificationChannelRegistry;

    @Autowired
    private WebhookChannelPlugin smsChannel;

    @Autowired
    private WeWorkRobotNotifyService weWorkRobotNotifyService;
    @Autowired
    private WeWorkApplicationNotifyService weWorkApplicationNotifyService;
    @Autowired
    private UserService userService;
    @Autowired
    private ApolloApplicationConfig apolloApplicationConfig;
    @Autowired
    private KafkaTemplate<String,String> kafkaTemplate;
    @Autowired
    private PhoneCallService phoneCallService;

    private final String OUT_EMAIL = "0";
    private final String SPLIT_LETTER = ";";

    @Override
    public AlertNotifyRespBO pushAlertMsgToQueue(AlertNotifyReqBO alertNotifyReqBO) {
        if (Boolean.FALSE.equals(apolloApplicationConfig.getEnableNotify())) {
            log.warn("Notify has been closed, alertNotifyReqBO is {}", alertNotifyReqBO);
            return AlertNotifyRespBO.close();
        }
        //测试环境白名单过滤
        this.getWhiteUserListFromUatEnv(alertNotifyReqBO);
        //黑名单用户过滤
        this.filterReceivers(alertNotifyReqBO);
        if (CollectionUtils.isEmpty(alertNotifyReqBO.getReceivers())) {
            log.warn("receiver set is empty after filter");
            return AlertNotifyRespBO.success();
        }
        if (alertNotifyReqBO.getBatchId() == null) {
            alertNotifyReqBO.setBatchId(System.currentTimeMillis());
        }
        ListenableFuture<SendResult<String,String>> sendResult = kafkaTemplate.send(KafkaTopicConfig.ALERT_NOTIFY_TOPIC,JSON.toJSONString(alertNotifyReqBO));
        sendResult.addCallback(new ListenableFutureCallback<SendResult<String, String>>() {
            @Override
            public void onFailure(Throwable throwable) {
                log.error("alert msg send kafka fail:",throwable);
            }

            @Override
            public void onSuccess(SendResult<String, String> stringStringSendResult) {
                log.info("alert msg send success:{}",stringStringSendResult.getProducerRecord());
            }
        });
        return AlertNotifyRespBO.success();
    }

    @Override
    public AlertNotifyRespBO sendWechatApplicationMsg(AlertNotifyReqBO alertNotifyReqBO) {
        if(Boolean.FALSE.equals(apolloApplicationConfig.getEnableWechatApplicationNotify())) {
            log.warn("WECHAT-APPLICATION notify has been closed, alertNotifyReqBO is {}", alertNotifyReqBO);
            return AlertNotifyRespBO.close();
        }
        String content = this.filterNotifyBody(alertNotifyReqBO.getNotifyContent());
        WeWorkApplicationNotifyReqBO weWorkApplicationNotifyReqBO = new WeWorkApplicationNotifyReqBO();
        weWorkApplicationNotifyReqBO.setContent(content);
        weWorkApplicationNotifyReqBO.setToUsers(alertNotifyReqBO.getReceivers());
        return weWorkApplicationNotifyService.sendMsg(weWorkApplicationNotifyReqBO);
    }

    @Override
    public AlertNotifyRespBO sendBroadcastPhoneCall(AlertNotifyReqBO alertNotifyReqBO) {
        if (Boolean.FALSE.equals(apolloApplicationConfig.getEnablePhoneNotify())) {
            log.warn("PHONE notify has been closed, alertNotifyReqBO is {}", alertNotifyReqBO);
            return AlertNotifyRespBO.close();
        }
        try {
            //替换掉空格，标签，转译符号
            String content = this.filterNotifyBody(alertNotifyReqBO.getNotifyContent());
            List<PhoneCallReqBO> phoneCallReqBOList = this.buildPhoneCallBroadcastReqBO(content,alertNotifyReqBO.getReceivers());
            PhoneCalledBroadcastRespBO phoneCalledBroadcastRespBO = phoneCallService.sendBroadcastPhoneCall(phoneCallReqBOList);
            return buildBoardCastPhoneCallRespList(phoneCalledBroadcastRespBO);
        } catch (Exception e) {
            log.error("phone call error:", e);
            throw e;
        }
    }

    @Override
    public AlertNotifyRespBO sendSinglePhoneCall(AlertNotifyReqBO alertNotifyReqBO) {
        if (Boolean.FALSE.equals(apolloApplicationConfig.getEnablePhoneNotify())) {
            log.warn("PHONE notify has been closed, alertNotifyReqBO is {}", alertNotifyReqBO);
            return AlertNotifyRespBO.close();
        }
        try {
            //替换掉空格，标签，转译符号
            String content = this.filterNotifyBody(alertNotifyReqBO.getNotifyContent());
            PhoneCallReqBO phoneCallReqBO = this.buildPhoneCallSingleReqBO(content,alertNotifyReqBO.getReceivers());
            PhoneCalledSingleRespBO phoneCalledSingleRespBO = phoneCallService.sendSinglePhoneCall(phoneCallReqBO);

            //电话推送通知
            MopsPhoneAlertRespBO result = phoneCalledSingleRespBO.getMopsPhoneAlertRespBO();

            if(AlertDispatcherConstants.MOPS_PHONE_CALL_SUCCESS_CODE.equals(result.getCode())) {
                AlertNotifyRespBO notifyRespBO = AlertNotifyRespBO.success();
                notifyRespBO.setExt(JsonUtils.toString(result));
                notifyRespBO.setSendResult(AlertSendResultEnum.SUCCESS);
                return notifyRespBO;
            }

            //电话通知群私聊推送
            AlertNotifyErrorRespBO errorRespBO = AlertNotifyErrorRespBO.builder()
                    .alertChannel(AlertChannelEnum.SINGLE_TELEPHONE.getCode())
                    .alertErrorCode(String.valueOf(result.getCode()))
                    .failReceivers(alertNotifyReqBO.getReceivers())
                    .build();
            return AlertNotifyRespBO.fail(errorRespBO);
        } catch (Exception e) {
            log.error("phone call error:", e);
            throw e;
        }
    }

    @Override
    public Map<String,AlertNotifyRespBO> sendRobotBroadcastMsg(AlertNotifyReqBO alertNotifyReqBO) {
        List<RobotNotifyBtnReqBO> btnList = Collections.emptyList();
        if (alertNotifyReqBO.isShowBtn()) {
            btnList = createDefaulIncidentBtnList(alertNotifyReqBO.getIncidentId());
        }
        Map<String,AlertNotifyRespBO> eachUrlNotifyRespMap = new HashMap<>();
        for (DispatchStepsConfig.GroupChatConfig config : alertNotifyReqBO.getGroupChannelList()) {
            AlertChannelEnum channelEnum = AlertChannelEnum.match(config.getChannelType());
            AssertUtils.isNotNull(channelEnum, "通知渠道异常: " + config);

            if (StringUtils.isBlank(config.getWebhookOrToken())) {
                log.error("WeWork group alert sent failed, invalid webhook url or token: {}", config.getWebhookOrToken());
                continue;
            }
            if (channelEnum == AlertChannelEnum.GROUP_WECHAT_ROBOT) {
                String webhook = config.getWebhookOrToken();
                WeWorkRobotNotifyReqBO reqBO = WeWorkRobotNotifyReqBO.buildBroadcastReqBO(
                        alertNotifyReqBO.getNotifyContent(),
                        webhook,
                        btnList
                );
                AlertNotifyRespBO alertNotifyRespBO = weWorkRobotNotifyService.sendBroadcastMsg(reqBO);
                if (!alertNotifyRespBO.isSuccess()) {
                    log.error("WeWork group alert sent failed, request : {}", JsonUtils.toString(reqBO));
                }
                eachUrlNotifyRespMap.put(webhook, alertNotifyRespBO);
            }
        }
        return eachUrlNotifyRespMap;
    }

    @Override
    public AlertNotifyRespBO sendRobotSingleMsg(AlertNotifyReqBO alertNotifyReqBO) {
        if (Boolean.FALSE.equals(apolloApplicationConfig.getEnableRobotNotify())) {
            log.warn("ROBOT-SINGLE notify has been closed, alertNotifyReqBO is {}", alertNotifyReqBO);
            return AlertNotifyRespBO.close();
        }
        List<RobotNotifyBtnReqBO> btnList = Collections.emptyList();
        if (alertNotifyReqBO.isShowBtn()) {
            btnList = createDefaulIncidentBtnList(alertNotifyReqBO.getIncidentId());
        }
        List<String> receiverNameList = alertNotifyReqBO.getReceivers();
        WeWorkRobotNotifyReqBO robotNotifyReqBO = WeWorkRobotNotifyReqBO.buildNotifyReqBO(receiverNameList, alertNotifyReqBO.getNotifyContent(), btnList, alertNotifyReqBO.getSeverity());
        return weWorkRobotNotifyService.sendMsg(robotNotifyReqBO);
    }

    @Override
    public AlertNotifyRespBO sendEmail(AlertNotifyReqBO alertNotifyReqBO) {
        if (Boolean.FALSE.equals(apolloApplicationConfig.getEnableMailNotify())) {
            log.warn("EMAIL notify has been closed, alertNotifyReqBO is {}", alertNotifyReqBO);
            return AlertNotifyRespBO.close();
        }
        List<UserPO> userPOS = userService.queryInUserNameList(alertNotifyReqBO.getReceivers());
        List<String> failNotifyUsers = new ArrayList<>();
        String batchId = UUID.randomUUID().toString();
        String content = this.filterNotifyBody(alertNotifyReqBO.getNotifyContent());
        for (UserPO userPO : userPOS) {
            String email = userPO.getEmail();
            if(StringUtils.isEmpty(email)) {
                failNotifyUsers.add(userPO.getUsername());
                continue;
            }
            NotificationChannelPlugin.Result result;
            try {
                // Body is rendered here now: the internal gateway used to render server-side
                // from templateId + contentMap, which no local transport can reproduce.
                NotificationChannelPlugin emailChannel = resolveEmailChannel();
                result = emailChannel.send(new NotificationChannelPlugin.Message(
                        Collections.singletonList(email),
                        apolloApplicationConfig.getEmailAlertTitle(),
                        content,
                        apolloApplicationConfig.getEmailAlertTemplateId(),
                        batchId,
                        UUID.randomUUID().toString(),
                        Collections.emptyMap()));
            } catch (Exception e) {
                // Previously this catch only logged, so a failure here left the user out of
                // failNotifyUsers and the alert was reported as delivered.
                log.error("sendEmail fail:", e);
                failNotifyUsers.add(userPO.getUsername());
                continue;
            }
            if (!result.isSuccess()) {
                failNotifyUsers.add(userPO.getUsername());
            }
        }
        if(CollectionUtils.isEmpty(failNotifyUsers)) {
            return AlertNotifyRespBO.success();
        }
        AlertNotifyErrorRespBO alertNotifyErrorRespBO = new AlertNotifyErrorRespBO();
        alertNotifyErrorRespBO.setAlertChannel(AlertChannelEnum.SINGLE_MAIL.getCode());
        alertNotifyErrorRespBO.setFailReceivers(failNotifyUsers);
        return AlertNotifyRespBO.fail(alertNotifyErrorRespBO);
    }

    @Override
    public AlertNotifyRespBO sendSms(AlertNotifyReqBO alertNotifyReqBO) {
        if (Boolean.FALSE.equals(apolloApplicationConfig.getEnableSmsNotify())) {
            log.warn("SMS notify has been closed, alertNotifyReqBO is {}", alertNotifyReqBO);
            return AlertNotifyRespBO.close();
        }
        List<UserPO> userPOS = userService.queryInUserNameList(alertNotifyReqBO.getReceivers());
        List<String> failNotifyUsers = new ArrayList<>();
        String batchId = UUID.randomUUID().toString();
        String content = this.filterNotifyBody(alertNotifyReqBO.getNotifyContent());
        for (UserPO userPO : userPOS) {
            if (StringUtils.isEmpty(userPO.getPhone())) {
                failNotifyUsers.add(userPO.getUsername());
                continue;
            }
            NotificationChannelPlugin.Result result;
            try {
                result = smsChannel.sendSms(new NotificationChannelPlugin.Message(
                        Collections.singletonList(userPO.getPhone()),
                        null,
                        content,
                        apolloApplicationConfig.getSmsAlertTemplateId(),
                        batchId,
                        UUID.randomUUID().toString(),
                        Collections.emptyMap()));
            } catch (Exception e) {
                // Same fix as the email path: a throw must mark the receiver as failed.
                log.error("sendSms fail:", e);
                failNotifyUsers.add(userPO.getUsername());
                continue;
            }
            if (!result.isSuccess()) {
                log.error("sms send failed for {}: {} (skipped={})",
                        userPO.getUsername(), result.getDetail(), result.isSkipped());
                failNotifyUsers.add(userPO.getUsername());
            }
        }
        if(CollectionUtils.isEmpty(failNotifyUsers)) {
            return AlertNotifyRespBO.success();
        }
        AlertNotifyErrorRespBO alertNotifyErrorRespBO = new AlertNotifyErrorRespBO();
        alertNotifyErrorRespBO.setAlertChannel(AlertChannelEnum.SINGLE_SMS.getCode());
        alertNotifyErrorRespBO.setFailReceivers(failNotifyUsers);
        return AlertNotifyRespBO.fail(alertNotifyErrorRespBO);
    }

    /**
     * 返回默认的按钮样式,携带故障id值
     *
     * @param incidentId
     * @return
     */
    private List<RobotNotifyBtnReqBO> createDefaulIncidentBtnList(String incidentId) {
        String btnJsonStr = apolloApplicationConfig.getRobotNotifyCardBtnJson();
        String btnFormatJson = btnJsonStr.replaceAll(AlertDispatcherConstants.INCIDENT_ID_REPLACE, incidentId);
        List<RobotNotifyBtnReqBO> robotNotifyBtnReqBOS = JSON.parseArray(btnFormatJson, RobotNotifyBtnReqBO.class);
        return robotNotifyBtnReqBOS;
    }


    /**
     * 构建默认语音通知对象(支持多人广播推送)
     * @param content
     * @param receiverList
     * @return
     */
    private PhoneCallReqBO buildPhoneCallSingleReqBO(String content, List<String> receiverList) {
        PhoneCallReqBO phoneCallReqBO = new PhoneCallReqBO();
        StringJoiner stj = new StringJoiner(SPLIT_LETTER);
        //每次调用都打乱接收人顺序，避免固定顺序导致的呼叫倾斜
        List<String> shuffledReceivers = new ArrayList<>(receiverList);
        Collections.shuffle(shuffledReceivers);
        for (String receiver : shuffledReceivers) {
            stj.add(receiver);
        }
        phoneCallReqBO.setReceiver(stj.toString());
        phoneCallReqBO.setTitle(apolloApplicationConfig.getPhoneCallNotifyTitle());
        phoneCallReqBO.setReadMsg(content);
        phoneCallReqBO.setContentMsg(content);
        return phoneCallReqBO;
    }

    /**
     * 构建默认语音通知对象(支持多人广播推送)
     * @param content
     * @param receiverList
     * @return
     */
    private List<PhoneCallReqBO> buildPhoneCallBroadcastReqBO(String content, List<String> receiverList) {
        List<PhoneCallReqBO> phoneCallReqBOS = new ArrayList<>();
        for (String receiver : receiverList) {
            PhoneCallReqBO phoneCallReqBO = new PhoneCallReqBO();
            phoneCallReqBO.setReceiver(receiver);
            phoneCallReqBO.setTitle(apolloApplicationConfig.getPhoneCallNotifyTitle());
            phoneCallReqBO.setReadMsg(content);
            phoneCallReqBO.setContentMsg(content);
            phoneCallReqBOS.add(phoneCallReqBO);
        }
        return phoneCallReqBOS;
    }

    /**
     * 测试环境的通知人白名单，避免造成干扰
     *
     * @param alertNotifyReqBO
     * @return
     */
    private void getWhiteUserListFromUatEnv(AlertNotifyReqBO alertNotifyReqBO) {
        if (!AlertHubEnvConstants.UAT.equals(apolloApplicationConfig.getNotifyEnv())) {
            return;
        }
        //测试环境才做白名单过滤
        alertNotifyReqBO.setReceivers(alertNotifyReqBO.getReceivers().stream().filter(apolloApplicationConfig.getNotifyWhiteUserList()::contains).collect(Collectors.toList()));
    }

    /**
     * 黑名单用户过滤
     *
     * @param alertNotifyReqBO
     */
    private void filterReceivers(AlertNotifyReqBO alertNotifyReqBO) {
        List<String> filterReceivers = new ArrayList<>();
        for (String receiver : alertNotifyReqBO.getReceivers()) {
            if (apolloApplicationConfig.getInValidUserList().contains(receiver)) {
                log.warn("{} in black list", receiver);
                continue;
            }
            filterReceivers.add(receiver);
        }
        alertNotifyReqBO.setReceivers(filterReceivers);
    }

    /**
     * 正则表达式：匹配HTML标签 | **符号 | >符号
     * @param alertContent
     * @return
     */
    private String filterNotifyBody(String alertContent) {
        if (StringUtils.isEmpty(alertContent)) {
            return alertContent;
        }
        return alertContent.replaceAll(apolloApplicationConfig.getNotifyContentFilterRegex(), "");
    }

    /**
     * 将群推送结果进行转换
     *
     * @param phoneCalledBroadcastRespBO
     * @return
     */
    private AlertNotifyRespBO buildBoardCastPhoneCallRespList(PhoneCalledBroadcastRespBO phoneCalledBroadcastRespBO) {
        Map<String, MopsPhoneAlertRespBO> mopsPhoneAlertRespBOMap = phoneCalledBroadcastRespBO.getResultMap();
        AlertNotifyRespBO alertNotifyRespBOS = new AlertNotifyRespBO();
        alertNotifyRespBOS.setSendResult(AlertSendResultEnum.SUCCESS);
        alertNotifyRespBOS.setAlertChannel(AlertChannelEnum.BROADCAST_TELEPHONE.getCode());
        alertNotifyRespBOS.setExt(JsonUtils.toString(mopsPhoneAlertRespBOMap.values()));
        return alertNotifyRespBOS;
    }

    /**
     * Resolves the email channel, failing loudly if no plugin registered it.
     *
     * <p>Returning a no-op would silently drop every email alert, which for an on-call
     * notification path is worse than a visible error.
     */
    private NotificationChannelPlugin resolveEmailChannel() {
        NotificationChannelPlugin plugin = notificationChannelRegistry.find(SmtpEmailChannelPlugin.CHANNEL);
        if (plugin == null) {
            throw new IllegalStateException("No notification plugin registered for channel '"
                    + SmtpEmailChannelPlugin.CHANNEL + "'; available="
                    + notificationChannelRegistry.all().keySet());
        }
        return plugin;
    }
}
