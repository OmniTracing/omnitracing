package io.omnitracing.alerthub.async.listener;

import com.alibaba.fastjson.JSON;
import io.omnitracing.alerthub.OperateAuditTypeEnum;
import io.omnitracing.alerthub.anno.EventBusListenerAnno;
import io.omnitracing.alerthub.async.EventListener;
import io.omnitracing.alerthub.common.bo.req.AlertBodyGenerateReqBO;
import io.omnitracing.alerthub.common.bo.req.AlertNotifyReqBO;
import io.omnitracing.alerthub.common.constants.AlertDispatcherConstants;
import io.omnitracing.alerthub.common.enums.AlertChannelEnum;
import io.omnitracing.alerthub.common.enums.NotifyTypeEnum;
import io.omnitracing.alerthub.config.ApolloApplicationConfig;
import io.omnitracing.alerthub.dto.operate.AuditNotify;
import io.omnitracing.alerthub.dto.operate.AuditStorm;
import io.omnitracing.alerthub.exception.BizException;
import io.omnitracing.alerthub.repository.domain.HubOperateAuditPO;
import io.omnitracing.alerthub.service.AlertNotifyService;
import io.omnitracing.alerthub.service.AlertTemplateService;
import io.omnitracing.alerthub.service.IncidentService;
import io.omnitracing.alerthub.service.OperateAuditService;
import io.omnitracing.alerthub.util.AlertDispatchScriptUtils;
import io.omnitracing.alerthub.util.AssertUtils;
import io.omnitracing.alerthub.web.controller.resp.IncidentInfoVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;


/**
 * @create 2024/1/23 21:03
 * @description 告警风暴通知
 */
@Service
@Slf4j
public class AuditStormEventListener implements EventListener {

    @Autowired
    private ApolloApplicationConfig apolloApplicationConfig;
    @Autowired
    private AlertNotifyService alertNotifyService;
    @Autowired
    private IncidentService incidentService;
    @Autowired
    private AlertTemplateService alertTemplateService;
    @Autowired
    private OperateAuditService operateAuditService;

    @EventBusListenerAnno(async = true)
    public void onEvent(AuditStorm auditStorm) {
        try {
            log.info("告警风暴通知事件：{}", JSON.toJSONString(auditStorm));
            IncidentInfoVO incidentInfoVO = incidentService.getIncidentInfo(auditStorm.getAuditBaseInfo().getRefId());
            AssertUtils.isNotNull(incidentInfoVO,"故障对象查询为空");
            String detailUrl = String.format(apolloApplicationConfig.getIncidentDetailPageUrl(),incidentInfoVO.getIncidentId());

            List<IncidentInfoVO.Responder> responders = incidentInfoVO.getResponders();
            List<String> responsederList = responders.stream().map(IncidentInfoVO.Responder::getResponderId).collect(Collectors.toList());
            Map<String, Object> paramMap = JSON.parseObject(JSON.toJSONString(incidentInfoVO), Map.class);
            paramMap.put(AlertDispatcherConstants.RECEIVER_PROP, AlertDispatchScriptUtils.buildReceiverStr(responsederList));
            paramMap.put(AlertDispatcherConstants.STORM_THRESHOLD, auditStorm.getThreshold());
            paramMap.put(AlertDispatcherConstants.INCIDENT_DETAIL_PAGE_URL, detailUrl);
            paramMap.put(AlertDispatcherConstants.NOTIFY_TYPE, NotifyTypeEnum.STORM_NOTIFY);
            AlertBodyGenerateReqBO alertBodyGenerateReqBO = AlertBodyGenerateReqBO.builder()
                    .notifyType(NotifyTypeEnum.STORM_NOTIFY)
                    .contentMap(paramMap)
                    .templateId(apolloApplicationConfig.getStormRobotNotifyTemplateId())
                    .build();
            AlertNotifyReqBO alertNotifyReqBO = new AlertNotifyReqBO();
            alertNotifyReqBO.setReceivers(responsederList);
            alertNotifyReqBO.setShowBtn(false);
            alertNotifyReqBO.setNotifyType(NotifyTypeEnum.STORM_NOTIFY);
            alertNotifyReqBO.setIncidentId(incidentInfoVO.getIncidentId());

            alertNotifyReqBO.setSingleChannelSet(findLastNotifyChannel(incidentInfoVO.getIncidentId()));

            alertNotifyReqBO.setNotifyContent(alertTemplateService.buildTransformResult(alertBodyGenerateReqBO));
            alertNotifyReqBO.setTemplateId(apolloApplicationConfig.getStormRobotNotifyTemplateId());
            alertNotifyReqBO.setSeverity(incidentInfoVO.getSeverity());
            alertNotifyService.pushAlertMsgToQueue(alertNotifyReqBO);
        } catch (BizException e) {
            throw new RuntimeException(e);
        }


    }

    /**
     * 查询相关告警之前使用的通知渠道
     *
     * @param incidentId
     * @return
     */
    private Set<Integer> findLastNotifyChannel(String incidentId) {
        HubOperateAuditPO hubOperateAuditPO = operateAuditService.queryLatestRecordByRefId(incidentId, OperateAuditTypeEnum.I_NOTIFY.getCode());
        Set<Integer> singleChannelSet = new HashSet<>();
        if (hubOperateAuditPO != null) {
            AuditNotify auditNotify = JSON.parseObject(hubOperateAuditPO.getDetail(),AuditNotify.class);
            AlertChannelEnum alertChannelEnum = AlertChannelEnum.match(auditNotify.getByCode());
            if (alertChannelEnum != null) {
                singleChannelSet.add(alertChannelEnum.getCode());
            }
        }
        //兜底异常情况
        if( singleChannelSet.isEmpty()) {
            singleChannelSet.add(AlertChannelEnum.SINGLE_WECHAT.getCode());
        }
        return singleChannelSet;
    }
}
