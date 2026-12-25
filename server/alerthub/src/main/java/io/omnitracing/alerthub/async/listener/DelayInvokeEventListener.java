package io.omnitracing.alerthub.async.listener;

import com.alibaba.fastjson.JSON;
import com.google.common.collect.Sets;
import io.omnitracing.alerthub.anno.EventBusListenerAnno;
import io.omnitracing.alerthub.async.EventBus;
import io.omnitracing.alerthub.async.EventListener;
import io.omnitracing.alerthub.async.event.NotifyUpgradeDelayEvent;
import io.omnitracing.alerthub.cache.CacheManager;
import io.omnitracing.alerthub.cache.object.ActiveIncident;
import io.omnitracing.alerthub.common.bo.req.AlertBodyGenerateReqBO;
import io.omnitracing.alerthub.common.bo.req.AlertNotifyReqBO;
import io.omnitracing.alerthub.common.bo.req.DelayMessageReqBO;
import io.omnitracing.alerthub.common.constants.AlertDispatcherConstants;
import io.omnitracing.alerthub.common.enums.*;
import io.omnitracing.alerthub.dto.operate.AuditAssign;
import io.omnitracing.alerthub.exception.BizException;
import io.omnitracing.alerthub.repository.domain.UserGroupMemberPO;
import io.omnitracing.alerthub.repository.domain.UserPO;
import io.omnitracing.alerthub.service.*;
import io.omnitracing.alerthub.service.IncidentService;
import io.omnitracing.alerthub.util.AlertDispatchScriptUtils;
import io.omnitracing.alerthub.util.UserUtil;
import io.omnitracing.alerthub.web.controller.req.AlertTemplateReqVO;
import io.omnitracing.alerthub.web.controller.req.DispatchStrategyConfig;
import io.omnitracing.alerthub.web.controller.req.DispatchStepsConfig;
import io.omnitracing.alerthub.util.BeanConvertUtils;
import lombok.extern.slf4j.Slf4j;
import org.apache.logging.log4j.util.Strings;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

import java.util.*;
import java.util.stream.Collectors;

import static org.springframework.util.CollectionUtils.isEmpty;

/**
 * @create 2024/1/18 10:19
 * @description 延迟消息回调通知事件
 */
@Component
@Slf4j
public class DelayInvokeEventListener implements EventListener {

    @Autowired
    private IncidentService incidentService;
    @Autowired
    private AlertNotifyService alertNotifyService;
    @Autowired
    private UserService userService;

    @Autowired
    private UserGroupMemberService userGroupMemberService;

    @Autowired
    private AlertTemplateService alertTemplateService;
    @Autowired
    private DelayMessageService delayMessageService;
    @Autowired
    private HubAlertSmartDispatchRelationService hubAlertSmartDispatchRelationService;
    @Autowired
    private EventBus eventBus;

    @Autowired
    private CacheManager cacheManager;

    @Autowired
    private DutyScheduleRuleService dutyScheduleRuleService;

    @EventBusListenerAnno(async = true)
    public void onEvent(NotifyUpgradeDelayEvent upgradeEvent) throws BizException {
        log.info("upgradeEvent is {}",JSON.toJSONString(upgradeEvent));
        final long groupId = upgradeEvent.getGroupId();
        final String incidentId = upgradeEvent.getIncidentId();

        ActiveIncident activeIncident = cacheManager.getIncidentCacheInfo(groupId, incidentId);
        if (activeIncident == null) {
            activeIncident = BeanConvertUtils.convert(incidentService.getIncidentInfo(incidentId), ActiveIncident.class);
            if (activeIncident == null) {
                log.error("告警升级异常, incidentId is " + incidentId);
                return;
            }
        }

        if (IncidentProgressEnum.CLOSED.getCode().equals(activeIncident.getProgress())) {
            return;
        }

        int lastLevel = upgradeEvent.getCurrentLevel() == null ? 1 : Math.max(upgradeEvent.getCurrentLevel(), 1);
        int newLevel = lastLevel + 1;

        // 升级期间故障被屏蔽, 等待屏蔽结束
        long snoozedLeftSeconds = activeIncident.getSnoozedBefore() - getCurrentSeconds();
        if (snoozedLeftSeconds > 0) {
            this.pushDelayMessage(groupId, incidentId, lastLevel, snoozedLeftSeconds, upgradeEvent.getDispatcherStrategyConfig(), upgradeEvent.getNotifyTemplateId(), upgradeEvent.getNotifyTransformRule());
            return;
        }

        DispatchStrategyConfig strategyConfig = upgradeEvent.getDispatcherStrategyConfig();
        List<DispatchStepsConfig> stepsConfigs = strategyConfig.getStepsConfigs();
        if (CollectionUtils.isEmpty(stepsConfigs)) {
            log.error("告警升级异常, strategyId is " + strategyConfig.getStrategyId());
            return;
        }
        if (newLevel > stepsConfigs.size()) {
            log.info("已触发过分派通知最高级别，分派升级结束，delayInvokeEvent :{}", upgradeEvent);
            return;
        }

        DispatchStepsConfig upgradedStep = stepsConfigs.get(newLevel - 1);

        if (AlertUpgradeTypeEnum.NOT_CLOSE_AND_NOT_HANDLING.getCode().equals(upgradedStep.getAlertUpgradeType()) &&
                IncidentProgressEnum.PROCESSING.getCode().equals(activeIncident.getProgress())) {
            // 设置了未关闭且未处理，则处理中忽略
            return;
        }
        log.info("upgrade activeIncident is:{}",JSON.toJSONString(activeIncident));

        Set<Long> dispatchUids = new HashSet<>(upgradedStep.getUserIdList());
        // 补充团队相关的成员
        List<UserGroupMemberPO> groupMembers = userGroupMemberService.queryInGroupId(upgradedStep.getGroupIdList());
        if (!CollectionUtils.isEmpty(groupMembers)) {
            dispatchUids.addAll(groupMembers.stream().map(UserGroupMemberPO::getUserId).collect(Collectors.toSet()));
        }

        //  值班信息
        Set<Long> scheduleUserList = dutyScheduleRuleService.queryOnDutyStaff(upgradedStep.getScheduleIdList());
        if (!CollectionUtils.isEmpty(scheduleUserList)) {
            dispatchUids.addAll(scheduleUserList);
        }

        if (upgradedStep.isSmart()) {
            // 智能分派
            List<Long> userIdList = hubAlertSmartDispatchRelationService.querySmartDispatchUserIds(activeIncident);
            log.info("告警升级后智能分派处理人，userIdList is {}",userIdList);
            dispatchUids.addAll(userIdList);
        }

        List<UserPO> userPOS = userService.queryByUserIds(dispatchUids.stream().distinct().collect(Collectors.toList()));
        List<String> usernameList = userPOS.stream().map(UserPO::getUsername).collect(Collectors.toList());

        // 升级分派，审计日志
        auditAssign(incidentId, Sets.newHashSet(usernameList), newLevel, strategyConfig);

        // 消息通知
        long templateId = upgradeEvent.getNotifyTemplateId() > 0 ? upgradeEvent.getNotifyTemplateId() : strategyConfig.getTemplateId();
        this.sendUpgradeLevelNotify(activeIncident, usernameList, upgradedStep, templateId, newLevel, upgradeEvent.getNotifyTransformRule());
        if (newLevel < stepsConfigs.size()) {
            this.pushDelayMessage(groupId, incidentId, newLevel, upgradedStep.getHandleTimeLimit() * 60,
                    upgradeEvent.getDispatcherStrategyConfig(), upgradeEvent.getNotifyTemplateId(), upgradeEvent.getNotifyTransformRule());
        }
    }

    /**
     * 升级分派，审计日志
     */
    private void auditAssign(String iid, Set<String> usernameList, Integer newLevel, DispatchStrategyConfig strategyConfig) {
        try {
            AuditAssign auditAssign = AuditAssign.toAuditAssign(iid, usernameList, AuditAssign.ESCALATE, UserUtil.getUsername())
                    .setLayerIdx(newLevel)
                    .setEscalateRuleId(strategyConfig.getStrategyId())
                    .setEscalateRuleName(strategyConfig.getStrategyName());
            eventBus.publishEvent(auditAssign);
        } catch (Exception e) {
            log.info("incident log audit operate error", e);
        }
    }

    /**
     * 投递延迟消息
     */
    private void pushDelayMessage(long groupId, String incidentId, int level, long delaySeconds, DispatchStrategyConfig strategyConfig, long notifyTemplateId, String notifyTransformRule) {
        NotifyUpgradeDelayEvent nextEvent = new NotifyUpgradeDelayEvent(groupId, incidentId, strategyConfig, level, notifyTemplateId, notifyTransformRule);
        DelayMessageReqBO delayMessageReqBO = new DelayMessageReqBO();
        delayMessageReqBO.setCode(DelayMessageTypeEnum.ALERT_UPGRADE_NOTIFY.getCode());
        delayMessageReqBO.setMessageBody(JSON.toJSONString(nextEvent));
        delayMessageReqBO.setDelaySeconds(delaySeconds);
        delayMessageService.push(delayMessageReqBO);
    }

    /**
     * 升级消息推送
     */
    private void sendUpgradeLevelNotify(ActiveIncident activeIncident,
                                        List<String> usernameList,
                                        DispatchStepsConfig stepsConfig,
                                        long templateId, long newLevel, String templateRule) {
        AlertNotifyReqBO alertNotifyReqBO = new AlertNotifyReqBO();
        alertNotifyReqBO.setReceivers(usernameList);
        alertNotifyReqBO.setIncidentId(activeIncident.getIncidentId());
        String severity = activeIncident.getSeverity();
        Set<Integer> singleChannelList = new HashSet<>();
        List<DispatchStepsConfig.GroupChatConfig> groupChatList = new ArrayList<>();
        //需要提前校验，否则会存在非法参数请求
        if (stepsConfig.isViaPersonal()) {
            // 单聊渠道发送
            if (SeverityEnum.CRITICAL.getCode().equals(severity)) {
                singleChannelList.addAll(stepsConfig.getCriticalChannels());
            } else if (SeverityEnum.WARNING.getCode().equals(severity)) {
                singleChannelList.addAll(stepsConfig.getWarningChannels());
            } else if (SeverityEnum.INFO.getCode().equals(severity)) {
                singleChannelList.addAll(stepsConfig.getInfoChannels());
            }
        }
        if (stepsConfig.isViaGroup()) {
            // 群聊渠道发送
            groupChatList.addAll(stepsConfig.getGroupChatList());
        }
        //私聊渠道作为兜底方式通知
        if (isEmpty(singleChannelList) && isEmpty(groupChatList)) {
            singleChannelList.addAll(stepsConfig.getAlertChannelList());
        }

        Map<String, Object> paramMap = JSON.parseObject(JSON.toJSONString(activeIncident), Map.class);
        paramMap.put(AlertDispatcherConstants.ALERT_LEVEL_PROP, newLevel);
        paramMap.put(AlertDispatcherConstants.RECEIVER_PROP, AlertDispatchScriptUtils.buildReceiverStr(usernameList));
        // 分派升级，通知模版优先使用告警规则配置的通知模版
        String notifyContent;
        if (Strings.isNotEmpty(templateRule)) {
            AlertTemplateReqVO alertTemplateReqVO = new AlertTemplateReqVO();
            alertTemplateReqVO.setTransformVal(JSON.toJSONString(paramMap));
            alertTemplateReqVO.setTransformRule(templateRule.trim());
            notifyContent = alertTemplateService.buildTransformResultByRule(alertTemplateReqVO);
        }else{
            AlertBodyGenerateReqBO alertBodyGenerateReqBO = AlertBodyGenerateReqBO.builder().contentMap(paramMap).templateId(templateId).notifyType(NotifyTypeEnum.UPLEVEL_NOTIFY).build();
            notifyContent = alertTemplateService.buildTransformResult(alertBodyGenerateReqBO);
        }

        alertNotifyReqBO.setSeverity(severity);
        alertNotifyReqBO.setNotifyContent(notifyContent);
        alertNotifyReqBO.setShowBtn(true);
        alertNotifyReqBO.setTemplateId(templateId);
        alertNotifyReqBO.setNotifyType(NotifyTypeEnum.UPLEVEL_NOTIFY);
        alertNotifyReqBO.setSingleChannelSet(singleChannelList);
        alertNotifyReqBO.setGroupChannelList(groupChatList);
        alertNotifyService.pushAlertMsgToQueue(alertNotifyReqBO);
        incidentService.addIncidentResponder(usernameList, activeIncident.getIncidentId());
    }

    private long getCurrentSeconds() {
        return System.currentTimeMillis() / 1000;
    }
}
