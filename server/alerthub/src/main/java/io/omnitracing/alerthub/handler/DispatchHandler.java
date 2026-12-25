package io.omnitracing.alerthub.handler;

import com.alibaba.fastjson.JSON;
import io.omnitracing.alerthub.util.transform.DataTransformer;
import io.omnitracing.alerthub.Constants;
import io.omnitracing.alerthub.async.event.AlertEvent;
import io.omnitracing.alerthub.cache.CacheManager;
import io.omnitracing.alerthub.cache.object.ActiveIncident;
import io.omnitracing.alerthub.config.ApolloApplicationConfig;
import io.omnitracing.alerthub.handler.context.ExchangeContext;
import io.omnitracing.alerthub.repository.domain.AlertRulePO;
import io.omnitracing.alerthub.repository.domain.AlertStrategyConfigPO;
import io.omnitracing.alerthub.repository.domain.UserGroupMemberPO;
import io.omnitracing.alerthub.repository.domain.UserPO;
import io.omnitracing.alerthub.service.*;
import io.omnitracing.alerthub.web.controller.req.DispatchStepsConfig;
import io.omnitracing.alerthub.web.controller.req.DispatchStrategyConfig;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;
import org.springframework.util.ObjectUtils;

import java.util.*;
import java.util.stream.Collectors;

import static org.springframework.util.CollectionUtils.isEmpty;

/**
 * 人员分派处理器
 */
@Order(Constants.DISPATCH_HANDLER_ORDER)
@Component
@Slf4j
public class DispatchHandler extends AbstractAlertHandler {

    @Autowired
    private AlertStrategyConfigService alertStrategyConfigService;
    @Autowired
    private UserService userService;
    @Autowired
    private AlertStrategyNotifyUserRelationService alertStrategyNotifyUserRelationService;
    @Autowired
    private HubAlertSmartDispatchRelationService hubAlertSmartDispatchRelationService;
    @Autowired
    private IncidentService incidentService;
    @Autowired
    private CacheManager cacheManager;
    @Autowired
    private BusiGroupMemberService busiGroupMemberService;

    @Autowired
    private UserGroupMemberService userGroupMemberService;

    @Autowired
    private DutyScheduleRuleService dutyScheduleRuleService;

    @Autowired
    private ApolloApplicationConfig apolloApplicationConfig;

    @Autowired
    private AlertRuleService alertRuleService;


    public DispatchHandler() {
        super(null);
    }

    @Override
    public void handle(ExchangeContext exchange) throws Exception {
        try {
            List<String> receiverNames = new ArrayList<>();
            ActiveIncident activeIncident = exchange.getIncident();

            // 指定分派人
            String[] originReceivers = exchange.getEvent().getReceivers();
            if (originReceivers != null && originReceivers.length > 0) {
                receiverNames.addAll(Arrays.asList(originReceivers));
            }

            // 获取分派策略id
            long dispatchStrategyId = this.getDispatchStrategyId(exchange);

            // 启用分派策略
            if (!exchange.getEvent().isDisableDispatchStrategy() || receiverNames.isEmpty() || dispatchStrategyId > 0) {
                String[] receiverNameArr = null;
                // TODO 修改匹配方式, 不要用 transformer 来搞.....
                AlertStrategyConfigPO alertStrategyConfigPO = null;
                try {
                    // 优先使用指定策略, 告警规则会关联策略
                    if (dispatchStrategyId > 0) {
                        alertStrategyConfigPO = alertStrategyConfigService.queryByStrategyId(dispatchStrategyId);
                    } else {
                        alertStrategyConfigPO = alertStrategyConfigService.match(activeIncident);
                    }
                } catch (Exception e) {
                    log.error("Match script error", e);
                }
                if (alertStrategyConfigPO != null) {

                    // TODO 调整配置获取方式....走配置缓存... 参考 GroupFilter
                    String strategyJson = alertStrategyConfigPO.getExtJson();
                    if (StringUtils.isBlank(strategyJson)) {
                        log.error("Holy Shit, 策略配置解析异常, json = " + strategyJson);
                    }
                    DispatchStrategyConfig configVO = JSON.parseObject(strategyJson, DispatchStrategyConfig.class);
                    if (isEmpty(configVO.getStepsConfigs())) {
                        throw new HandleException("分派环节配置异常, json = " + strategyJson);
                    }
                    exchange.setDispatchStrategy(configVO);

                    // 改为走配置项... 不然业务组新成员拉不到...
//                List<AlertStrategyNotifyUserRelationPO> alertStrategyNotifyUserRelationPOS =
//                        alertStrategyNotifyUserRelationService.queryByStrategyIdAndLevel(alertStrategyConfigPO.getStrategyId(), AlertDispatcherConstants.ALERT_BEGIN_LEVEL);

                    DispatchStepsConfig _1stStepConfig = configVO.getStepsConfigs().get(0);
                    Set<Long> dispatchUids = new HashSet<>(_1stStepConfig.getUserIdList());

                    // 补充团队相关的成员
                    List<UserGroupMemberPO> groupMembers = userGroupMemberService.queryInGroupId(_1stStepConfig.getGroupIdList());
                    if (!CollectionUtils.isEmpty(groupMembers)) {
                        dispatchUids.addAll(groupMembers.stream().map(UserGroupMemberPO::getUserId).collect(Collectors.toSet()));
                    }

                    //  值班信息
                    Set<Long> scheduleUserList = dutyScheduleRuleService.queryOnDutyStaff(_1stStepConfig.getScheduleIdList());
                    if (!CollectionUtils.isEmpty(scheduleUserList)) {
                        dispatchUids.addAll(scheduleUserList);
                    }

                    if (_1stStepConfig.isSmart()) {
                        // 智能分派
                        List<Long> userIdList = hubAlertSmartDispatchRelationService.querySmartDispatchUserIds(activeIncident);
                        log.info("告警升级后智能分派处理人，strategyId is {}, userIdList is {}", alertStrategyConfigPO.getStrategyId(), userIdList);
                        dispatchUids.addAll(userIdList);
                        receiverNameArr = mergeReceiver(userService.queryByUserIds(userIdList.stream().distinct().collect(Collectors.toList())), exchange.getEvent());
                    } else {
                        receiverNameArr = mergeReceiver(userService.queryByUserIds(dispatchUids), exchange.getEvent());
                    }

                }

                if (ObjectUtils.isEmpty(receiverNameArr)) {
                    log.info("故障没有匹配到分派人，默认通知全组人员，id:{}", activeIncident.getIncidentId());
                    List<Long> currentBusiGroupUserIdList = busiGroupMemberService.queryByBizGroupId(activeIncident.getGroupId());
                    List<UserPO> userPOS = userService.queryByUserIds(currentBusiGroupUserIdList);
                    receiverNameArr = userPOS.stream().map(UserPO::getUsername).toArray(String[]::new);
                }
                log.info("故障分派人:{},故障id:{},执行策略:{}", receiverNameArr, activeIncident.getIncidentId(), JSON.toJSONString(alertStrategyConfigPO));
                if (receiverNameArr != null && receiverNameArr.length > 0) {
                    receiverNames.addAll(Arrays.asList(receiverNameArr));
                }
            }
            log.info("故障分派人:{},故障id:{}", receiverNames, activeIncident.getIncidentId());

            if (ObjectUtils.isEmpty(receiverNames)) {
                log.error("分派异常: 无匹配人员, 故障id:{}", activeIncident.getIncidentId());
                return;
            }

            activeIncident.setReceivers(receiverNames.stream().distinct().collect(Collectors.toList()).toArray(new String[0]));
            incidentService.addIncidentResponder(receiverNames, activeIncident.getIncidentId());
            cacheManager.updateIncidentStat(activeIncident);

            if (hasNext()) {
                getNext().handle(exchange);
            }

        } catch (Exception t) {
            throw new HandleException("分派逻辑异常", t);
        }

    }

    /**
     * 获取分派策略ID
     * @param exchange
     * @return
     */
    private long getDispatchStrategyId(ExchangeContext exchange) {
        // 获取分派策略ID
        AlertRulePO alertRulePO = alertRuleService.queryById(exchange.getEvent().getRuleId());
        if (alertRulePO == null) {
            return 0L;
        }
        Long dispatchStrategyId = alertRulePO.getDispatchStrategyId();
        if (dispatchStrategyId == null) {
            return 0L;
        }
        return dispatchStrategyId;
    }

    /**
     * 设置默认的告警人
     *
     * @param exchange
     */
//    private String[] getDefaultExceptionHandlerUser(ExchangeContext exchange) {
//        String str = userMap.get(String.valueOf(exchange.getEvent().getGroupId()));
//        if (StringUtils.isNotBlank(str)) {
//            return str.split(",");
//        }
        // fallback receiver lookup removed
//    }

    /**
     * 如果回调通知那边携带了receiver，则需要进行汇总通知
     *
     * @param strategyUserPOList
     * @param alertEvent
     * @return
     */
    private String[] mergeReceiver(List<UserPO> strategyUserPOList, AlertEvent alertEvent) {
        Set<String> newReceiverSet = new HashSet<>();
        String[] originReceivers = alertEvent.getReceivers();
        if (originReceivers != null) {
            for (String originReceiver : originReceivers) {
                newReceiverSet.add(originReceiver);
            }
        }
        List<String> matchUsernameList = strategyUserPOList.stream().map(UserPO::getUsername).collect(Collectors.toList());
        for (String matchUsername : matchUsernameList) {
            newReceiverSet.add(matchUsername);
        }
        return newReceiverSet.toArray(new String[newReceiverSet.size()]);
    }


    private String replaceSpecialChar(String input) {
        return input.replaceAll("\n", "").replaceAll(" ", "");
    }

}
