package io.omnitracing.alerthub.comsumer;

import com.alibaba.fastjson.JSON;
import com.google.common.collect.Sets;
import io.omnitracing.alerthub.async.EventBus;
import io.omnitracing.alerthub.async.event.AlertRetryDelayEvent;
import io.omnitracing.alerthub.cache.CacheKey;
import io.omnitracing.alerthub.common.bo.req.AlertNotifyReqBO;
import io.omnitracing.alerthub.common.bo.req.DelayMessageReqBO;
import io.omnitracing.alerthub.common.bo.resp.AlertNotifyErrorRespBO;
import io.omnitracing.alerthub.common.bo.resp.AlertNotifyRespBO;
import io.omnitracing.alerthub.common.constants.AlertMetricsConstants;
import io.omnitracing.alerthub.common.enums.*;
import io.omnitracing.alerthub.config.ApolloApplicationConfig;
import io.omnitracing.alerthub.config.KafkaTopicConfig;
import io.omnitracing.alerthub.dto.operate.AuditNotify;
import io.omnitracing.alerthub.repository.domain.AlertNotifyRecordPO;
import io.omnitracing.alerthub.service.AlertNotifyRecordService;
import io.omnitracing.alerthub.service.AlertNotifyService;
import io.omnitracing.alerthub.service.AlertTemplateService;
import io.omnitracing.alerthub.service.DelayMessageService;
import io.omnitracing.alerthub.util.AssertUtils;
import io.opentelemetry.api.OpenTelemetry;
import io.opentelemetry.api.common.AttributeKey;
import io.opentelemetry.api.common.Attributes;
import io.opentelemetry.api.common.AttributesBuilder;
import io.opentelemetry.api.metrics.DoubleHistogram;
import io.opentelemetry.api.metrics.LongCounter;
import io.opentelemetry.api.metrics.LongHistogram;
import io.opentelemetry.api.metrics.Meter;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.redisson.Redisson;
import org.redisson.api.RAtomicLong;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Component;

import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.TimeUnit;

/**
 * @create 2024/12/2 16:02
 * @description 告警消息消费者
 */
@Component
@Slf4j
public class AlertNotifyConsumer {

    @Autowired
    private AlertNotifyService alertNotifyService;
    @Autowired
    private AlertTemplateService alertTemplateService;
    @Autowired
    private Redisson redisson;
    @Autowired
    private ApolloApplicationConfig apolloApplicationConfig;
    @Autowired
    private EventBus eventBus;
    @Autowired
    private DelayMessageService delayMessageService;
    @Autowired
    @Qualifier("alertNotifyCounter")
    private LongCounter alertNotifyCounter;
    @Autowired
    private AlertNotifyRecordService alertNotifyRecordService;

    @KafkaListener(topics = KafkaTopicConfig.ALERT_NOTIFY_TOPIC, groupId = "tcd-alerthub-notify")
    public void consume(String body) {
        try {
            if (Boolean.FALSE.equals(apolloApplicationConfig.getNotifyMsgConsumeSwitch())) {
                log.warn("alert notify msg consume switch is false");
                return;
            }
            log.info("alert notify msg consume:{}", body);
            AlertNotifyReqBO alertNotifyReqBO = JSON.parseObject(body, AlertNotifyReqBO.class);
            Set<Integer> alertChannelSet = new HashSet<>();
            List<AlertNotifyRespBO> eachChannelNotifyResultList = new ArrayList<>();
            //私聊通知
            if (CollectionUtils.isNotEmpty(alertNotifyReqBO.getSingleChannelSet())) {
                for (Integer alertChannel : alertNotifyReqBO.getSingleChannelSet()) {
                    //判断渠道是否有达到限制次数，如果达到则切换渠道
                    AlertChannelEnum alertChannelEnum = changeChannelIfLimit(alertChannel);
                    alertChannelSet.add(alertChannelEnum.getCode());
                    AlertNotifyRespBO singleNotifyResp = this.doSingleNotify(alertNotifyReqBO, alertChannelEnum);
                    singleNotifyResp.setAlertChannel(alertChannelEnum.getCode());
                    eachChannelNotifyResultList.add(singleNotifyResp);
                    //如果某渠道通知失败，则重试只针对该渠道的失败用户即可
                    this.doHandleAfterSendNotify(singleNotifyResp, alertNotifyReqBO, alertChannelEnum);
                }
            }
            //群聊通知
            if (CollectionUtils.isNotEmpty(alertNotifyReqBO.getGroupChannelList())) {
                alertChannelSet.add(AlertChannelEnum.GROUP_WECHAT_ROBOT.getCode());
                Map<String,AlertNotifyRespBO> alertNotifyRespBOMap = alertNotifyService.sendRobotBroadcastMsg(alertNotifyReqBO);
                for (AlertNotifyRespBO weChatGroupNotifyRespBO : alertNotifyRespBOMap.values()) {
                    this.doHandleAfterSendNotify(weChatGroupNotifyRespBO,alertNotifyReqBO,AlertChannelEnum.GROUP_WECHAT_ROBOT);
                    weChatGroupNotifyRespBO.setAlertChannel(AlertChannelEnum.GROUP_WECHAT_ROBOT.getCode());
                    eachChannelNotifyResultList.add(weChatGroupNotifyRespBO);
                }
            }
            this.recordNotify(alertNotifyReqBO,alertChannelSet,eachChannelNotifyResultList);
            alertTemplateService.incrTemplateUseTime(alertNotifyReqBO.getTemplateId());
        } catch (Exception e) {
            log.error("alert notify consume error: ", e);
        }
    }

    /**
     * 私信通知+群通知 后置处理
     * @param alertNotifyRespBO
     * @param alertNotifyReqBO
     * @param alertChannelEnum
     */
    private void doHandleAfterSendNotify(AlertNotifyRespBO alertNotifyRespBO, AlertNotifyReqBO alertNotifyReqBO, AlertChannelEnum alertChannelEnum) {
        if (alertNotifyRespBO.isSuccess()) {
            operateAuditEvent(alertNotifyReqBO, alertChannelEnum);
        } else {
            log.warn("send alert fail error: {}", JSON.toJSONString(alertNotifyRespBO));
            doRetryNotify(alertNotifyReqBO, alertChannelEnum, alertNotifyRespBO.getErrorRespBO().getFailReceivers());
        }
        rptAlertMetrics(alertNotifyRespBO, alertChannelEnum);
    }

    /**
     * 上报告警指标
     *
     * @param alertNotifyRespBO
     * @param alertChannelEnum
     */
    private void rptAlertMetrics(AlertNotifyRespBO alertNotifyRespBO, AlertChannelEnum alertChannelEnum) {
        AttributesBuilder attrs = Attributes.builder();
        if (alertNotifyRespBO.isSuccess()) {
            attrs.put(AttributeKey.stringKey(AlertMetricsConstants.ALERT_NOTIFY_RESULT), "success");
        } else {
            attrs.put(AttributeKey.stringKey(AlertMetricsConstants.ALERT_NOTIFY_RESULT), "fail");
        }
        AlertNotifyErrorRespBO errorRespBO = alertNotifyRespBO.getErrorRespBO();
        attrs.put(AttributeKey.stringKey(AlertMetricsConstants.ALERT_CHANNEL), String.valueOf(alertChannelEnum.getCode()));
        if (errorRespBO.getAlertErrorCode() != null) {
            attrs.put(AttributeKey.stringKey(AlertMetricsConstants.ALERT_ERROR_CODE), String.valueOf(errorRespBO.getAlertErrorCode()));
        }
        alertNotifyCounter.add(1, attrs.build());
    }

    /**
     * 消息重试通知
     *
     * @param alertNotifyReqBO
     * @param retryAlertChannel
     * @param failUsers
     */
    private void doRetryNotify(AlertNotifyReqBO alertNotifyReqBO, AlertChannelEnum retryAlertChannel, List<String> failUsers) {
        AlertNotifyReqBO retryNotify = new AlertNotifyReqBO();
        BeanUtils.copyProperties(alertNotifyReqBO, retryNotify);
        if (AlertChannelEnum.GROUP_WECHAT_ROBOT.equals(retryAlertChannel)) {
            retryNotify.setSingleChannelSet(Collections.emptySet());
        } else {
            retryNotify.setSingleChannelSet(Sets.newHashSet(retryAlertChannel.getCode()));
            retryNotify.setGroupChannelList(Collections.emptyList());
        }
        retryNotify.setReceivers(failUsers);
        //消费端有个配置，控制最大重试次数
        retryNotify.setRetryTimes(retryNotify.getRetryTimes() + 1);
        AlertRetryDelayEvent alertRetryDelayEvent = new AlertRetryDelayEvent();
        alertRetryDelayEvent.setRetryNotifyBO(retryNotify);
        //30秒后重试
        DelayMessageReqBO delayMessageReqBO = new DelayMessageReqBO();
        delayMessageReqBO.setDelaySeconds(30);
        delayMessageReqBO.setCode(DelayMessageTypeEnum.ALERT_RETRY_NOTIFY.getCode());
        delayMessageReqBO.setMessageBody(JSON.toJSONString(alertRetryDelayEvent));
        delayMessageService.push(delayMessageReqBO);
    }

    /**
     * 私聊消息通知
     *
     * @param alertNotifyReqBO
     * @param alertChannelEnum
     * @return
     */
    private AlertNotifyRespBO doSingleNotify(AlertNotifyReqBO alertNotifyReqBO, AlertChannelEnum alertChannelEnum) {
        try {
            AlertNotifyRespBO notifyRespBO = null;
            switch (alertChannelEnum) {
                case SINGLE_MAIL:
                    notifyRespBO = alertNotifyService.sendEmail(alertNotifyReqBO);
                    break;
                case SINGLE_SMS:
                    notifyRespBO = alertNotifyService.sendSms(alertNotifyReqBO);
                    break;
                case SINGLE_TELEPHONE:
                    notifyRespBO = alertNotifyService.sendSinglePhoneCall(alertNotifyReqBO);
                    break;
                case BROADCAST_TELEPHONE:
                    notifyRespBO = alertNotifyService.sendBroadcastPhoneCall(alertNotifyReqBO);
                    break;
                case SINGLE_WECHAT:
                    notifyRespBO = alertNotifyService.sendRobotSingleMsg(alertNotifyReqBO);
                    break;
                case SINGLE_WECHAT_APPLICATION:
                    notifyRespBO = alertNotifyService.sendWechatApplicationMsg(alertNotifyReqBO);
                    break;
                default:
                    break;
            }
            return notifyRespBO;
        }catch (Exception e) {
            log.error("doSingleNotify unknown error is ", e);
            AlertNotifyErrorRespBO errorRespBO = new AlertNotifyErrorRespBO();
            errorRespBO.setAlertChannel(alertChannelEnum.getCode());
            errorRespBO.setAlertErrorCode(String.valueOf(AlertNotifyFailCodeEnum.UNKNOWN_ERROR.getCode()));
            errorRespBO.setFailReceivers(alertNotifyReqBO.getReceivers());
            return AlertNotifyRespBO.fail(errorRespBO);
        }
    }


    /**
     * 如果渠道超限制，则更换渠道
     *
     * @param alertChannel
     * @return
     */
    private AlertChannelEnum changeChannelIfLimit(Integer alertChannel) {
        AlertChannelEnum channelEnum = AlertChannelEnum.match(alertChannel);
        AssertUtils.isNotNull(channelEnum, "invalid channel:" + alertChannel);
        String dayStr = new SimpleDateFormat("yyyyMMdd").format(new Date());
        RAtomicLong channelNotifyTimes = redisson.getAtomicLong(CacheKey.CHANNEL_NOTIFY_LIMIT.format(channelEnum.name(), dayStr));
        channelNotifyTimes.expire(1, TimeUnit.DAYS);
        long currentTimes = channelNotifyTimes.incrementAndGet();
        boolean isOverUserTime = false;
        if (AlertChannelEnum.SINGLE_SMS.equals(channelEnum)) {
            isOverUserTime = currentTimes > apolloApplicationConfig.getSmsNotifyLimit();
        } else if (AlertChannelEnum.SINGLE_TELEPHONE.equals(channelEnum) || AlertChannelEnum.BROADCAST_TELEPHONE.equals(channelEnum)) {
            isOverUserTime = currentTimes > apolloApplicationConfig.getPhoneNotifyLimit();
        } else if (AlertChannelEnum.SINGLE_MAIL.equals(channelEnum)) {
            isOverUserTime = currentTimes > apolloApplicationConfig.getMailNotifyLimit();
        }
        if (isOverUserTime) {
            log.warn("origin channel {} has been changed to SINGLE_WECHAT_APPLICATION", channelEnum.name());
            return AlertChannelEnum.SINGLE_WECHAT_APPLICATION;
        }
        return channelEnum;
    }

    /**
     * 告警通知记录
     *
     * @param alertNotifyReqBO
     * @param alertChannelEnumSet
     * @param eachChannelNotifyResultList
     */
    private void recordNotify(AlertNotifyReqBO alertNotifyReqBO, Set<Integer> alertChannelEnumSet,List<AlertNotifyRespBO> eachChannelNotifyResultList) {
        AlertNotifyRecordPO recordPO = new AlertNotifyRecordPO();
        recordPO.setAlertChannels(JSON.toJSONString(alertChannelEnumSet));
        recordPO.setGroupNotifySet(JSON.toJSONString(alertNotifyReqBO.getGroupChannelList()));
        recordPO.setSingleNotifySet(JSON.toJSONString(alertNotifyReqBO.getReceivers()));
        BeanUtils.copyProperties(alertNotifyReqBO, recordPO);
        if (alertNotifyReqBO.getNotifyType()!=null) {
            recordPO.setNotifyType(alertNotifyReqBO.getNotifyType().name());
        }
        //记录所有告警通道的通知结果情况
        recordPO.setNotifyResult(JSON.toJSONString(eachChannelNotifyResultList));
        recordPO.setBatchId(alertNotifyReqBO.getBatchId());
        alertNotifyRecordService.save(recordPO);
    }

    private void operateAuditEvent(AlertNotifyReqBO alertNotifyReqBO, AlertChannelEnum channelEnum) {
        if (alertNotifyReqBO == null || CollectionUtils.isEmpty(alertNotifyReqBO.getReceivers())) {
            return;
        }
        // 告警恢复不通知
        NotifyTypeEnum notifyTypeEnum = alertNotifyReqBO.getNotifyType();
        if (notifyTypeEnum == NotifyTypeEnum.RECOVER_NOTIFY) {
            return;
        }
        try {
            AuditNotify auditNotify = AuditNotify.toAuditNotify(alertNotifyReqBO, channelEnum);
            eventBus.publishEvent(auditNotify);
        } catch (Exception e) {
            log.error("notify log audit operate error", e);
        }
    }

}

