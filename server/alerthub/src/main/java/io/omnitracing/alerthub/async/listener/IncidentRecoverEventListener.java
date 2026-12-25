package io.omnitracing.alerthub.async.listener;

import com.alibaba.fastjson.JSON;
import io.omnitracing.alerthub.OperateAuditTypeEnum;
import io.omnitracing.alerthub.anno.EventBusListenerAnno;
import io.omnitracing.alerthub.async.EventBus;
import io.omnitracing.alerthub.async.EventListener;
import io.omnitracing.alerthub.async.event.AlertEvent;
import io.omnitracing.alerthub.async.event.IncidentRecoverEvent;
import io.omnitracing.alerthub.cache.object.ActiveIncident;
import io.omnitracing.alerthub.common.bo.req.AlertBodyGenerateReqBO;
import io.omnitracing.alerthub.common.bo.req.AlertNotifyReqBO;
import io.omnitracing.alerthub.common.constants.AlertDispatcherConstants;
import io.omnitracing.alerthub.common.constants.AlertEventConstants;
import io.omnitracing.alerthub.common.enums.AlertChannelEnum;
import io.omnitracing.alerthub.common.enums.AuditSourceEnum;
import io.omnitracing.alerthub.common.enums.NotifyTypeEnum;
import io.omnitracing.alerthub.config.ApolloApplicationConfig;
import io.omnitracing.alerthub.dto.operate.AuditRslv;
import io.omnitracing.alerthub.repository.domain.AlertNotifyRecordPO;
import io.omnitracing.alerthub.repository.domain.HubOperateAuditPO;
import io.omnitracing.alerthub.repository.mapper.HubOperateAuditMapper;
import io.omnitracing.alerthub.service.AlertNotifyRecordService;
import io.omnitracing.alerthub.service.AlertNotifyService;
import io.omnitracing.alerthub.service.AlertTemplateService;
import io.omnitracing.alerthub.service.OperateAuditService;
import io.omnitracing.alerthub.util.AlertDispatchScriptUtils;
import io.omnitracing.alerthub.web.controller.req.DispatchStepsConfig;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.ArrayUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

/**
 * @create 2024/3/20 20:12
 */
@Service
@Slf4j
public class IncidentRecoverEventListener implements EventListener {

    @Autowired
    private EventBus eventBus;
    @Autowired
    private ApolloApplicationConfig apolloApplicationConfig;
    @Autowired
    private AlertNotifyRecordService alertNotifyRecordService;
    @Autowired
    private AlertTemplateService alertTemplateService;
    @Autowired
    private AlertNotifyService alertNotifyService;
    @Autowired
    private OperateAuditService operateAuditService;

    private final static List<OperateAuditTypeEnum> EXPECT_NOTIFY_TYPES = Arrays.asList(
            OperateAuditTypeEnum.I_NOTIFY,
            OperateAuditTypeEnum.I_ASSIGN,
            OperateAuditTypeEnum.I_STORM);

    @EventBusListenerAnno(async = true)
    public void onEvent(IncidentRecoverEvent event) {
        if (event == null || event.getIncident() == null) {
            return;
        }
        ActiveIncident incident = event.getIncident();
        eventBus.publishEvent(AuditRslv.toAuditRslvEvent(incident.getIncidentId(), AlertDispatcherConstants.SYSTEM_CLOSE, AuditSourceEnum.EVENT.getName()));
        log.info("故障恢复:id:{},title:{}", incident.getIncidentId(),incident.getTitle());
        sendRecoverNotify(incident);
    }

    /**
     * 发送告警恢复通知
     *
     * @param incident
     */
    private void sendRecoverNotify(ActiveIncident incident) {
        try {
            //先前被静默过的故障，不用发送恢复通知
            if (isSilenceIncidentPreviously(incident)) {
                log.info("silence incident:{} not send", incident.getIncidentId());
                return;
            }
            AlertNotifyReqBO alertNotifyReqBO = this.buildRecoverAlertNotifyReqBO(incident);
            log.info("故障恢复告警请求:{}", JSON.toJSONString(alertNotifyReqBO));
            alertNotifyService.pushAlertMsgToQueue(alertNotifyReqBO);
        }catch (Exception e) {
            log.error("故障恢复告警异常:",e);
        }
    }

    /**
     * 判断是否包含期望的审计类型
     *
     * @param activeIncident
     * @return
     */
    private boolean isSilenceIncidentPreviously(ActiveIncident activeIncident) {
        return StringUtils.isNotBlank(activeIncident.getLabels().get(AlertEventConstants.SILENCE_RULE_ID));
    }


    /**
     * 构建告警恢复通知reqBO
     *
     * @param activeIncident
     * @return
     */
    private AlertNotifyReqBO buildRecoverAlertNotifyReqBO(ActiveIncident activeIncident) {
        List<AlertNotifyRecordPO> alertNotifyRecordPOS = alertNotifyRecordService.queryByIncidentId(activeIncident.getIncidentId());
        List<String> responderUsers = new ArrayList<>();
        AlertNotifyReqBO alertNotifyReqBO = new AlertNotifyReqBO();
        alertNotifyReqBO.setIncidentId(activeIncident.getIncidentId());
        alertNotifyReqBO.setSeverity(activeIncident.getSeverity());
        // 恢复事件操作日志记录参数
        alertNotifyReqBO.setNotifyType(NotifyTypeEnum.RECOVER_NOTIFY);
        alertNotifyReqBO.setShowBtn(false);

        Set<Integer> totalSingleAlertChannels = new HashSet<>();
        List<DispatchStepsConfig.GroupChatConfig> totalGroupChatConfigs = new ArrayList<>();
        //告警通知模版id
        Long notifyTemplateId = null;
        for (AlertNotifyRecordPO alertNotifyRecordPO : alertNotifyRecordPOS) {
            if (StringUtils.isBlank(alertNotifyRecordPO.getAlertChannels())) {
                continue;
            }
            Set<Integer> tempChannels = JSON.parseObject(alertNotifyRecordPO.getAlertChannels(),Set.class);
            if (CollectionUtils.isEmpty(tempChannels)) {
                continue;
            }
            notifyTemplateId = alertNotifyRecordPO.getTemplateId();
            if (alertNotifyRecordPO.getGroupNotifySet()!=null) {
                //群聊通知配置项
                List<DispatchStepsConfig.GroupChatConfig> groupChannelList = JSON.parseArray(alertNotifyRecordPO.getGroupNotifySet(),DispatchStepsConfig.GroupChatConfig.class);
                totalGroupChatConfigs.addAll(groupChannelList);
            }
            Set<Integer> singleAlertChannels = tempChannels.stream().filter(item-> !item.equals(AlertChannelEnum.GROUP_WECHAT_ROBOT.getCode())).collect(Collectors.toSet());
            if (CollectionUtils.isNotEmpty(singleAlertChannels)) {
                totalSingleAlertChannels.addAll(singleAlertChannels);
                Set<String> responderSet = JSON.parseObject(alertNotifyRecordPO.getSingleNotifySet(),Set.class);
                responderUsers.addAll(responderSet);
            }
        }
        alertNotifyReqBO.setTemplateId(Optional.ofNullable(notifyTemplateId).orElse(apolloApplicationConfig.getRecoverNotifyTemplateId()));
        alertNotifyReqBO.setReceivers(responderUsers);
        String detailUrl = String.format(apolloApplicationConfig.getIncidentDetailPageUrl(), activeIncident.getIncidentId());
        Map<String, Object> paramMap = JSON.parseObject(JSON.toJSONString(activeIncident), Map.class);
        paramMap.put(AlertDispatcherConstants.RECEIVER_PROP, AlertDispatchScriptUtils.buildReceiverStr(responderUsers));
        paramMap.put(AlertDispatcherConstants.INCIDENT_DETAIL_PAGE_URL, detailUrl);
        AlertBodyGenerateReqBO reqBO = AlertBodyGenerateReqBO.builder().templateId(alertNotifyReqBO.getTemplateId()).contentMap(paramMap).notifyType(NotifyTypeEnum.RECOVER_NOTIFY).build();
        alertNotifyReqBO.setNotifyContent(alertTemplateService.buildTransformResult(reqBO));
        //故障之前告警通知过的所有渠道集合（包含多次故障升级的各个阶段的渠道）
        alertNotifyReqBO.setSingleChannelSet(totalSingleAlertChannels);
        //故障之前告警通知过的所有群机器人集合（包含多次故障升级的各个阶段的渠道）
        alertNotifyReqBO.setGroupChannelList(totalGroupChatConfigs.stream().distinct().collect(Collectors.toList()));
        return alertNotifyReqBO;
    }

}
