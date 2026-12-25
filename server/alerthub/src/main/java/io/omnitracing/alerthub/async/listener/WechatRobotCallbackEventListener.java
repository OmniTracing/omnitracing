package io.omnitracing.alerthub.async.listener;

import io.omnitracing.alerthub.anno.EventBusListenerAnno;
import io.omnitracing.alerthub.async.EventListener;
import io.omnitracing.alerthub.async.event.WechatRobotCallbackEvent;
import io.omnitracing.alerthub.common.bo.req.WechatRobotCallBackBtnValue;
import io.omnitracing.alerthub.common.constants.AlertDispatcherConstants;
import io.omnitracing.alerthub.common.enums.AuditSourceEnum;
import io.omnitracing.alerthub.common.enums.IncidentProgressEnum;
import io.omnitracing.alerthub.config.ApolloApplicationConfig;
import io.omnitracing.alerthub.service.AiAnalysisService;
import io.omnitracing.alerthub.service.IncidentService;
import io.omnitracing.alerthub.util.AssertUtils;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;

/**
 * @create 2024/1/24 19:51
 * @description 企业微信机器人点击回调监听器
 */
@Service
@Slf4j
public class WechatRobotCallbackEventListener implements EventListener {

    @Resource
    private IncidentService incidentService;
    @Autowired
    private ApolloApplicationConfig apolloApplicationConfig;
    @Autowired
    private AiAnalysisService aiAnalysisService;

    @EventBusListenerAnno(async = true)
    public void onEvent(WechatRobotCallbackEvent wechatRobotCallbackEvent) {
        log.info("wechatRobotCallbackEvent is {}", wechatRobotCallbackEvent);
        String callbackId = wechatRobotCallbackEvent.getCallbackId();
        WechatRobotCallBackBtnValue wechatRobotCallBackBtnValue = parseWechatRobotCallBackBtnValue(wechatRobotCallbackEvent.getBtnValue());
        log.info("wechatRobotCallBackBtnValue is {}",wechatRobotCallBackBtnValue);
        AssertUtils.isNotBlank(callbackId, "机器人回调事件id不能为空");
        try {
            if (callbackId.startsWith(apolloApplicationConfig.getRobotCallbackIdPrefix())) {
                String incidentId = wechatRobotCallBackBtnValue.getIncidentId();
                wechatRobotCallbackEvent.setIncidentId(incidentId);
                String[] incidentIdArr = {incidentId};
                IncidentProgressEnum progressEnum = IncidentProgressEnum.match(wechatRobotCallbackEvent.getBtnName());
                switch (progressEnum) {
                    case PROCESSING:
                        incidentService.ack(incidentIdArr, wechatRobotCallbackEvent.getUsername());
                        break;
                    case SHIELD:
                        incidentService.batchWakeOrSnoozed(incidentIdArr,wechatRobotCallBackBtnValue.getSnoozeMinute());
                        break;
                    case CLOSED:
                        incidentService.close(incidentIdArr,wechatRobotCallbackEvent.getUsername(), AuditSourceEnum.WCARD.getName());
                        break;
                    case AI_ANALYSIS:
                        aiAnalysisService.sendAiAnalysisLink(wechatRobotCallbackEvent);
                        break;
                    default:
                        break;
                }
            }
        } catch (Exception e) {
            log.error("handle event error:", e);
        }
    }

    /**
     * 机器人回调按钮，点击后进行解析
     * @param btnValue
     * @return
     */
    private static WechatRobotCallBackBtnValue parseWechatRobotCallBackBtnValue(String btnValue) {
        AssertUtils.isNotBlank(btnValue,"回调的btnValue内容异常");
        WechatRobotCallBackBtnValue wechatRobotCallBackBtnValue = new WechatRobotCallBackBtnValue();
        String[] valueItem = btnValue.split("&&");
        for (String valueContent : valueItem) {
            String[] keyValueContent = valueContent.split("=");
            String keyName = keyValueContent[0];
            String value = keyValueContent[1];
            if(AlertDispatcherConstants.INCIDENT_ID_KEY.equals(keyName)){
                wechatRobotCallBackBtnValue.setIncidentId(value);
            } else if (AlertDispatcherConstants.SNOOZE_MINUTE.equals(keyName)) {
                wechatRobotCallBackBtnValue.setSnoozeMinute(Integer.valueOf(value));
            }
        }
        return wechatRobotCallBackBtnValue;
    }

}
