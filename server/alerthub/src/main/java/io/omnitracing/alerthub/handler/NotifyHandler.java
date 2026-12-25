package io.omnitracing.alerthub.handler;

import com.alibaba.fastjson.JSON;
import com.google.common.collect.Sets;
import io.omnitracing.alerthub.Constants;
import io.omnitracing.alerthub.async.EventBus;
import io.omnitracing.alerthub.async.event.NotifyUpgradeDelayEvent;
import io.omnitracing.alerthub.common.bo.req.AlertBodyGenerateReqBO;
import io.omnitracing.alerthub.common.bo.req.AlertNotifyReqBO;
import io.omnitracing.alerthub.common.bo.req.DelayMessageReqBO;
import io.omnitracing.alerthub.common.enums.AlertChannelEnum;
import io.omnitracing.alerthub.common.enums.DelayMessageTypeEnum;
import io.omnitracing.alerthub.common.enums.NotifyTypeEnum;
import io.omnitracing.alerthub.common.enums.SeverityEnum;
import io.omnitracing.alerthub.config.ApolloApplicationConfig;
import io.omnitracing.alerthub.dto.operate.AuditAssign;
import io.omnitracing.alerthub.handler.context.ExchangeContext;
import io.omnitracing.alerthub.repository.domain.AlertStrategyConfigPO;
import io.omnitracing.alerthub.service.*;
import io.omnitracing.alerthub.util.AlertDispatchScriptUtils;
import io.omnitracing.alerthub.util.UserUtil;
import io.omnitracing.alerthub.web.controller.req.AlertTemplateReqVO;
import io.omnitracing.alerthub.web.controller.req.DispatchStrategyConfig;
import io.omnitracing.alerthub.web.controller.req.DispatchStepsConfig;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.apache.logging.log4j.util.Strings;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.concurrent.Executor;
import java.util.stream.Collectors;

import static com.google.common.base.Preconditions.checkNotNull;
import static io.omnitracing.alerthub.common.constants.AlertDispatcherConstants.*;
import static org.springframework.util.CollectionUtils.isEmpty;

/**
 * 通知处理器
 */
@Order(Constants.NOTIFY_HANDLER_ORDER)
@Component
@Slf4j
public class NotifyHandler extends AbstractAlertHandler {

    public NotifyHandler() {
        super(null);
    }

    @Autowired
    private AlertNotifyService alertNotifyService;
    @Autowired
    private ApolloApplicationConfig apolloApplicationConfig;
    @Autowired
    private AlertTemplateService alertTemplateService;
    @Autowired
    private AlertStrategyConfigService alertStrategyConfigService;
    @Autowired
    private DelayMessageService delayMessageService;
    @Autowired
    private EventBus eventBus;

    @Override
    public void handle(ExchangeContext exchange) throws Exception {
        checkNotNull(exchange, "context must not be null");
        if (exchange.needNotify()) {
            try {
                //默认走私聊机器人通知
                Set<Integer> singleChannelList = new HashSet<>();
                List<DispatchStepsConfig.GroupChatConfig> groupChannelList = new ArrayList<>();

                final long groupId = exchange.getIncident().getGroupId();
                final String incidentId = exchange.getIncident().getIncidentId();
                final String severity = exchange.getIncident().getSeverity();

                // 接收人以dispatchHandler的参数为准
                List<String> receiverNameList = Arrays.stream(exchange.getIncident().getReceivers()).distinct().collect(Collectors.toList());
                Long templateId = apolloApplicationConfig.getDefaultNotifyTemplateId();
                DispatchStrategyConfig strategyConfig = exchange.getDispatchStrategy();

                if (strategyConfig != null) {
                    templateId = strategyConfig.getTemplateId();

                    DispatchStepsConfig _1stStepConfig = strategyConfig.getStepsConfigs().get(0);
                    if (_1stStepConfig.isViaPersonal()) {
                        // 单聊渠道发送
                        if (SeverityEnum.CRITICAL.getCode().equals(severity)) {
                            singleChannelList.addAll(_1stStepConfig.getCriticalChannels());
                        } else if (SeverityEnum.WARNING.getCode().equals(severity)) {
                            singleChannelList.addAll(_1stStepConfig.getWarningChannels());
                        } else if (SeverityEnum.INFO.getCode().equals(severity)) {
                            singleChannelList.addAll(_1stStepConfig.getInfoChannels());
                        }
                    }
                    if (_1stStepConfig.isViaGroup()) {
                        // 群聊渠道发送
                        groupChannelList.addAll(_1stStepConfig.getGroupChatList());
                    }
                    // 切换通道配置方式前的兼容逻辑
                    if (isEmpty(singleChannelList) && isEmpty(groupChannelList)) {
                        singleChannelList.addAll(_1stStepConfig.getAlertChannelList());
                    }

                    if (strategyConfig.getStepsConfigs().size() > 1) {
                        // 存在升级动作的延迟消息
                        DelayMessageReqBO message = new DelayMessageReqBO();
                        message.setCode(DelayMessageTypeEnum.ALERT_UPGRADE_NOTIFY.getCode());
                        message.setMessageBody(
                                JSON.toJSONString(new NotifyUpgradeDelayEvent(groupId, incidentId, strategyConfig, ALERT_BEGIN_LEVEL,
                                        exchange.getEvent().getNotifyTemplateId(), exchange.getEvent().getNotifyTransformRule())));
                        message.setDelaySeconds(_1stStepConfig.getHandleTimeLimit() * 60);

                        delayMessageService.push(message);
                    }
                }
                //默认异常数据需要走私聊机器人进行兜底
                if (isEmpty(singleChannelList) && isEmpty(groupChannelList)) {
                    singleChannelList.add(AlertChannelEnum.SINGLE_WECHAT.getCode());
                }

                Map<String, Object> paramMap = JSON.parseObject(JSON.toJSONString(exchange.getIncident()), Map.class);
                paramMap.put(ALERT_LEVEL_PROP, ALERT_BEGIN_LEVEL_STR);
                paramMap.put(RECEIVER_PROP, AlertDispatchScriptUtils.buildReceiverStr(receiverNameList));

                // 优先使用告警规则中配置的通知模版内容 或 模版id
                if (exchange.getEvent().getNotifyTemplateId() > 0){
                    templateId = exchange.getEvent().getNotifyTemplateId();
                }

                // 转换通知模版内容
                String alertContent = "";
                if (Strings.isNotEmpty(exchange.getEvent().getNotifyTransformRule())) {
                    AlertTemplateReqVO alertTemplateReqVO = new AlertTemplateReqVO();
                    alertTemplateReqVO.setTransformVal(JSON.toJSONString(paramMap));
                    alertTemplateReqVO.setTransformRule(exchange.getEvent().getNotifyTransformRule().trim());
                    alertContent = alertTemplateService.buildTransformResultByRule(alertTemplateReqVO);
                }else{
                    AlertBodyGenerateReqBO reqBO = AlertBodyGenerateReqBO.builder().templateId(templateId).contentMap(paramMap).notifyType(NotifyTypeEnum.FIRST_NOTIFY).build();
                    alertContent = alertTemplateService.buildTransformResult(reqBO);
                }

                if (StringUtils.isBlank(alertContent)) {
                    throw new HandleException("告警模版转换失败, templateId:" + templateId + ",paramMap:" + JSON.toJSONString(paramMap));
                }

                AlertNotifyReqBO alertNotifyReqBO = new AlertNotifyReqBO();
                alertNotifyReqBO.setReceivers(receiverNameList);
                alertNotifyReqBO.setIncidentId(incidentId);
                alertNotifyReqBO.setTemplateId(templateId);
                alertNotifyReqBO.setSeverity(severity);
                alertNotifyReqBO.setSingleChannelSet(singleChannelList);
                alertNotifyReqBO.setGroupChannelList(groupChannelList);  // 群聊单独处理
                alertNotifyReqBO.setNotifyContent(alertContent);
                alertNotifyReqBO.setShowBtn(true);
                alertNotifyReqBO.setNotifyType(NotifyTypeEnum.FIRST_NOTIFY);

                // 分派审计日志
                auditAssign(incidentId, receiverNameList, strategyConfig);

                // 消息推送
                alertNotifyService.pushAlertMsgToQueue(alertNotifyReqBO);

            } catch (Exception e) {
                log.error("分派逻辑异常,error is ", e);
            }
        }

        if (hasNext()) {
            getNext().handle(exchange);
        }

    }

    /**
     * 分派审计日志
     * @param incidentId
     * @param receiverNameList
     */
    private void auditAssign(String incidentId, List<String> receiverNameList, DispatchStrategyConfig strategyConfig) {
        Long strategyId = strategyConfig != null ? strategyConfig.getStrategyId() : apolloApplicationConfig.getDefaultNotifyStrategyId();
        String ruleName = strategyConfig != null ? strategyConfig.getStrategyName() : "默认兜底分派策略";
        AuditAssign auditAssign = AuditAssign.toAuditAssign(incidentId, Sets.newHashSet(receiverNameList), AuditAssign.ESCALATE, UserUtil.getUsername())
                .setLayerIdx(1)
                .setEscalateRuleId(strategyId)
                .setEscalateRuleName(ruleName);
        eventBus.publishEvent(auditAssign);
    }


}
