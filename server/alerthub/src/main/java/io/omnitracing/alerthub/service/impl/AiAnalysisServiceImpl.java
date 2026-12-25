package io.omnitracing.alerthub.service.impl;

import io.omnitracing.alerthub.StatusEnum;
import io.omnitracing.alerthub.client.ai.ObservationAiClient;
import io.omnitracing.alerthub.client.ai.dto.AnalysisSummaryRespDTO;
import io.omnitracing.alerthub.async.event.WechatRobotCallbackEvent;
import io.omnitracing.alerthub.common.bo.req.AlertBodyGenerateReqBO;
import io.omnitracing.alerthub.common.bo.req.AlertNotifyReqBO;
import io.omnitracing.alerthub.common.bo.req.WeWorkRobotNotifyReqBO;
import io.omnitracing.alerthub.common.enums.AlertChannelEnum;
import io.omnitracing.alerthub.common.enums.NotifyTypeEnum;
import io.omnitracing.alerthub.config.ApolloApplicationConfig;
import io.omnitracing.alerthub.repository.domain.HisIncidentPO;
import io.omnitracing.alerthub.service.*;
import io.omnitracing.alerthub.util.AssertUtils;
import io.omnitracing.alerthub.util.JsonUtils;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.Map;

/**
 * @date 2026/5/25
 * @description ai分析服务实现
 */
@Service
@Slf4j
public class AiAnalysisServiceImpl implements AiAnalysisService {

    @Autowired
    private IncidentService incidentService;

    @Autowired
    private KafkaTemplate<String, String> kafkaTemplate;

    @Autowired
    private WeWorkRobotNotifyService weWorkRobotNotifyService;

    @Autowired
    private AlertNotifyService alertNotifyService;

    @Autowired
    private ApolloApplicationConfig apolloApplicationConfig;

    @Autowired
    private AlertTemplateService alertTemplateService;

    /** Replaces the Dubbo IncidentAnalysisFacade / AnalysisSummaryFacade references (ADR-0002). */
    @Autowired
    private ObservationAiClient observationAiClient;


    @Override
    public void sendAiAnalysisLink(WechatRobotCallbackEvent wechatRobotCallbackEvent) {
        String incidentId = wechatRobotCallbackEvent.getIncidentId();
        String username = wechatRobotCallbackEvent.getUsername();

        //基础参数判断
        AssertUtils.isTrue(StringUtils.isNotBlank(incidentId) && StringUtils.isNotBlank(username), "invalid params");
        HisIncidentPO hisIncidentPO = incidentService.getByIncidentId(incidentId);
        AssertUtils.isNotNull(hisIncidentPO, "incident not found");

        //调用observation-ai服务，提交ai诊断任务
        Long sessionId = this.submitAiAnalysisTask(incidentId, username);
        Map<String, Object> contentMap = JsonUtils.toMap(JsonUtils.toString(hisIncidentPO), String.class, Object.class);
        contentMap.put("sessionId", sessionId);

        AlertBodyGenerateReqBO reqBO = AlertBodyGenerateReqBO.builder()
                .templateId(apolloApplicationConfig.getAiGuideTemplateId())
                .contentMap(contentMap)
                .notifyType(NotifyTypeEnum.AI_ANALYSIS_NOTIFY).build();
        
        //回调通知客户端，推送跳转链接
        String alertContent = alertTemplateService.buildTransformResult(reqBO);
        WeWorkRobotNotifyReqBO robotNotifyReqBO = WeWorkRobotNotifyReqBO.buildNotifyReqBO(Collections.singletonList(username),
                alertContent, null, null);
        robotNotifyReqBO.setWebHookUrl(this.getRobotWebhookByRobotId(wechatRobotCallbackEvent.getRobotId()));
        weWorkRobotNotifyService.sendMsg(robotNotifyReqBO);

        log.info("aiAnalysis send msg,incidentId:{},username:{}", incidentId, username);
    }

    @Override
    public AnalysisSummaryRespDTO getAnalysisSummary(String incidentId) {
        try {
            return observationAiClient.getSummary(incidentId);
        } catch (Exception e) {
            log.error("getAnalysisSummary error, incidentId:{}", incidentId, e);
            throw new RuntimeException("获取AI诊断报告失败", e);
        }
    }

    /**
     * 根据回调的robotId去识别机器人severity
     *
     * @param robotId
     * @return
     */
    private String getRobotWebhookByRobotId(String robotId) {
        Map<String, String> robotIdNotifyUrlMap = apolloApplicationConfig.getRobotIdWebhookUrlMap();
        String webhookUrl = robotIdNotifyUrlMap.get(robotId);
        AssertUtils.isNotBlank(webhookUrl,"robotId is invalid:" + robotId);
        return webhookUrl;
    }

    /**
     * 提交ai诊断任务
     *
     * @param incidentId
     * @param username
     * @return
     */
    private Long submitAiAnalysisTask(String incidentId, String username) {
        try {
            Long sessionId = observationAiClient.submit(incidentId, username);
            AssertUtils.isNotNull(sessionId, "ai analysis submit returned no sessionId");
            return sessionId;
        }catch (Exception e) {
            log.error("submitAiAnalysisTask error,incidentId:{},username:{}", incidentId, username, e);
            throw new RuntimeException("提交AI分析任务失败", e);
        }
    }

}
