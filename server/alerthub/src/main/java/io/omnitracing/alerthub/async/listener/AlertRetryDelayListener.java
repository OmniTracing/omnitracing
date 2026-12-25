package io.omnitracing.alerthub.async.listener;

import com.alibaba.fastjson.JSON;
import io.omnitracing.alerthub.anno.EventBusListenerAnno;
import io.omnitracing.alerthub.async.EventListener;
import io.omnitracing.alerthub.async.event.AlertRetryDelayEvent;
import io.omnitracing.alerthub.common.bo.req.AlertNotifyReqBO;
import io.omnitracing.alerthub.config.ApolloApplicationConfig;
import io.omnitracing.alerthub.repository.domain.AlertRetryErrorRecordPO;
import io.omnitracing.alerthub.service.AlertNotifyService;
import io.omnitracing.alerthub.service.AlertRetryErrorRecordService;
import io.omnitracing.alerthub.service.DelayMessageService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * @create 2024/12/3 10:59
 * @description 告警重试监听器
 */
@Component
@Slf4j
public class AlertRetryDelayListener implements EventListener {

    @Autowired
    private DelayMessageService delayMessageService;
    @Autowired
    private AlertNotifyService alertNotifyService;
    @Autowired
    private ApolloApplicationConfig apolloApplicationConfig;
    @Autowired
    private AlertRetryErrorRecordService alertRetryErrorRecordService;

    @EventBusListenerAnno(async = true)
    public void onEvent(AlertRetryDelayEvent alertRetryDelayEvent) {
        AlertNotifyReqBO alertNotifyReqBO = alertRetryDelayEvent.getRetryNotifyBO();
        log.info("retry alert notify request:{}",alertNotifyReqBO);
        if (alertNotifyReqBO.getRetryTimes() <= apolloApplicationConfig.getMaxNotifyRetryTimes()) {
            alertNotifyService.pushAlertMsgToQueue(alertNotifyReqBO);
        } else {
            log.error("reach max retry times,request is :{}", JSON.toJSONString(alertNotifyReqBO));
            AlertRetryErrorRecordPO errorRecord = new AlertRetryErrorRecordPO();
            errorRecord.setErrorBody(JSON.toJSONString(alertRetryDelayEvent.getRetryNotifyBO()));
            errorRecord.setNotifyUsers(JSON.toJSONString(alertNotifyReqBO.getReceivers()));
            alertRetryErrorRecordService.record(errorRecord);
        }
    }

}
