package io.omnitracing.alerthub.service.impl;

import com.alibaba.fastjson.JSON;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.google.common.collect.Maps;
import com.google.common.collect.Sets;
import io.omnitracing.alerthub.async.EventBus;
import io.omnitracing.alerthub.cache.object.ActiveIncident;
import io.omnitracing.alerthub.common.bo.req.AlertBodyGenerateReqBO;
import io.omnitracing.alerthub.common.bo.req.AlertNotifyReqBO;
import io.omnitracing.alerthub.common.constants.AlertDispatcherConstants;
import io.omnitracing.alerthub.common.enums.AlertChannelEnum;
import io.omnitracing.alerthub.common.enums.NotifyTypeEnum;
import io.omnitracing.alerthub.config.ApolloApplicationConfig;
import io.omnitracing.alerthub.dto.operate.AuditAssign;
import io.omnitracing.alerthub.exception.BizException;
import io.omnitracing.alerthub.repository.domain.AlertStrategyNotifyUserRelationPO;
import io.omnitracing.alerthub.repository.domain.HisIncidentRespondersPO;
import io.omnitracing.alerthub.repository.mapper.AlertStrategyNotifyUserRelationMapper;
import io.omnitracing.alerthub.service.AlertHubAsyncEsSyncService;
import io.omnitracing.alerthub.service.AlertNotifyService;
import io.omnitracing.alerthub.service.AlertStrategyNotifyUserRelationService;
import io.omnitracing.alerthub.service.AlertTemplateService;
import io.omnitracing.alerthub.service.HubAlertSmartDispatchRelationService;
import io.omnitracing.alerthub.service.IncidentService;
import io.omnitracing.alerthub.service.UserService;
import io.omnitracing.alerthub.util.AlertDispatchScriptUtils;
import io.omnitracing.alerthub.util.AssertUtils;
import io.omnitracing.alerthub.util.UserUtil;
import io.omnitracing.alerthub.web.controller.req.ChangeFollowerReqVO;
import io.omnitracing.alerthub.web.controller.resp.IncidentInfoVO;
import io.omnitracing.alerthub.util.BeanConvertUtils;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.redisson.api.RList;
import org.redisson.api.RedissonClient;
import org.redisson.codec.JsonJacksonCodec;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.Resource;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import static io.omnitracing.alerthub.cache.CacheKey.USER_NOTIFY_RELATION_CACHE;

/**
 * @create 2023/12/27 16:44
 * @description
 */
@Service
@Slf4j
public class AlertStrategyNotifyUserRelationServiceImpl extends ServiceImpl<AlertStrategyNotifyUserRelationMapper, AlertStrategyNotifyUserRelationPO> implements AlertStrategyNotifyUserRelationService {

    @Resource
    private RedissonClient redisson;
    @Autowired
    private UserService userService;
    @Autowired
    private ApolloApplicationConfig apolloApplicationConfig;
    @Autowired
    private IncidentRespondersService incidentRespondersService;

    @Autowired
    private AlertHubAsyncEsSyncService alertHubAsyncEsSyncService;
    @Autowired
    private AlertNotifyService alertNotifyService;
    @Autowired
    private IncidentService incidentService;
    @Autowired
    private AlertTemplateService alertTemplateService;
    @Autowired
    private HubAlertSmartDispatchRelationService hubAlertSmartDispatchRelationService;

    @Autowired
    private EventBus eventBus;

    @Override
    public List<AlertStrategyNotifyUserRelationPO> queryByStrategyId(Long strategyId) {
        //todo cache?
        LambdaQueryWrapper<AlertStrategyNotifyUserRelationPO> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(AlertStrategyNotifyUserRelationPO::getStrategyId, strategyId);
        return getBaseMapper().selectList(queryWrapper);
    }

    @Override
    public List<AlertStrategyNotifyUserRelationPO> queryByStrategyIdAndLevel(Long strategyId, Integer level) {
        RList<AlertStrategyNotifyUserRelationPO> alertStrategyNotifyUserRelationList = redisson.getList(USER_NOTIFY_RELATION_CACHE.format(String.valueOf(strategyId), String.valueOf(level)), JsonJacksonCodec.INSTANCE);
        List<AlertStrategyNotifyUserRelationPO> alertStrategyNotifyUserRelationPOS = alertStrategyNotifyUserRelationList.range(0, 1000);
        if (!CollectionUtils.isEmpty(alertStrategyNotifyUserRelationPOS)) {
            return alertStrategyNotifyUserRelationPOS;
        }
        LambdaQueryWrapper<AlertStrategyNotifyUserRelationPO> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(AlertStrategyNotifyUserRelationPO::getStrategyId, strategyId);
        queryWrapper.eq(AlertStrategyNotifyUserRelationPO::getLevel, level);
        alertStrategyNotifyUserRelationPOS = getBaseMapper().selectList(queryWrapper);
        if (!CollectionUtils.isEmpty(alertStrategyNotifyUserRelationPOS)) {
            alertStrategyNotifyUserRelationList.addAll(alertStrategyNotifyUserRelationPOS);
            alertStrategyNotifyUserRelationList.expire(5, TimeUnit.MINUTES);
        }
        return alertStrategyNotifyUserRelationPOS;
    }

    @Override
    public boolean batchInsert(List<AlertStrategyNotifyUserRelationPO> alertStrategyNotifyUserRelationPOS) {
        this.saveBatch(alertStrategyNotifyUserRelationPOS);
        for (AlertStrategyNotifyUserRelationPO alertStrategyNotifyUserRelationPO : alertStrategyNotifyUserRelationPOS) {
            removeCache(alertStrategyNotifyUserRelationPO.getStrategyId(), alertStrategyNotifyUserRelationPO.getLevel());
        }
        return true;
    }

    @Override
    public boolean deleteByStrategyId(Long strategyId) {
        Map<String, Object> paramMap = Maps.newHashMapWithExpectedSize(1);
        paramMap.put("strategy_id", strategyId);
        getBaseMapper().deleteByMap(paramMap);
        return true;
    }

    @Override
    public boolean removeCache(Long strategyId, Integer level) {
        redisson.getList(USER_NOTIFY_RELATION_CACHE.format(String.valueOf(strategyId), String.valueOf(level)), JsonJacksonCodec.INSTANCE).delete();
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean changeIncidentFollower(ChangeFollowerReqVO changeFollowerReqVO) {
        AssertUtils.isNotEmpty(changeFollowerReqVO.getFollowers(), "跟进人不能为空");
        AssertUtils.isNotNull(changeFollowerReqVO.getIncidentId(), "故障id不能为空");
        String incidentId = changeFollowerReqVO.getIncidentId();
        log.info("故障id:{},后续跟进人:{}", incidentId, changeFollowerReqVO.getFollowers());
        LambdaQueryWrapper<HisIncidentRespondersPO> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(HisIncidentRespondersPO::getIncidentId, changeFollowerReqVO.getIncidentId());
        List<HisIncidentRespondersPO> currentResponders = incidentRespondersService.getBaseMapper().selectList(queryWrapper);
        //之前的故障分派人员
        List<Long> originIdList = currentResponders.stream().map(item -> item.getId()).collect(Collectors.toList());
        if(CollectionUtils.isNotEmpty(originIdList)) {
            incidentRespondersService.getBaseMapper().deleteBatchIds(originIdList);
        }
        List<String> newHandleUsers = changeFollowerReqVO.getFollowers();
        long currentSecond = System.currentTimeMillis() / 1000;
        List<HisIncidentRespondersPO> newHisIncidentList = new ArrayList<>(newHandleUsers.size());
        for (String username : newHandleUsers) {
            HisIncidentRespondersPO hisIncidentRespondersPO = new HisIncidentRespondersPO();
            hisIncidentRespondersPO.setIncidentId(changeFollowerReqVO.getIncidentId());
            hisIncidentRespondersPO.setAssignedAt(currentSecond);
            hisIncidentRespondersPO.setResponderId(username);
            newHisIncidentList.add(hisIncidentRespondersPO);
        }
        incidentRespondersService.saveBatch(newHisIncidentList);
        alertHubAsyncEsSyncService.syncIncidentByIncidentIdAsync(incidentId);
        //新人发送告警通知
        try {
            IncidentInfoVO incidentInfo = incidentService.getIncidentInfo(incidentId);
            ActiveIncident activeIncident = buildNewLevelActiveIncident(incidentInfo);
            activeIncident.setTitle("【重新指派】" + activeIncident.getTitle());
            activeIncident.setLastTime(currentSecond);
            Long smartDispatchTemplateId = hubAlertSmartDispatchRelationService.querySmartDispatchTemplateId(activeIncident);
            AlertNotifyReqBO alertNotifyReqBO = new AlertNotifyReqBO();
            alertNotifyReqBO.setReceivers(newHandleUsers);
            alertNotifyReqBO.setIncidentId(incidentId);
            alertNotifyReqBO.setSingleChannelSet(Sets.newHashSet(AlertChannelEnum.SINGLE_WECHAT.getCode()));
            Map<String, Object> paramMap = JSON.parseObject(JSON.toJSONString(activeIncident), Map.class);
            paramMap.put(AlertDispatcherConstants.ALERT_LEVEL_PROP, AlertDispatcherConstants.ALERT_BEGIN_LEVEL_STR);
            paramMap.put(AlertDispatcherConstants.RECEIVER_PROP, AlertDispatchScriptUtils.buildReceiverStr(newHandleUsers));
            AlertBodyGenerateReqBO reqBO = AlertBodyGenerateReqBO.builder().notifyType(NotifyTypeEnum.CHANGE_RECEIVER_NOTIFY).contentMap(paramMap).templateId(smartDispatchTemplateId).build();
            String transformContent = alertTemplateService.buildTransformResult(reqBO);
            alertNotifyReqBO.setNotifyContent(transformContent);
            alertNotifyReqBO.setShowBtn(true);
            alertNotifyReqBO.setSeverity(incidentInfo.getSeverity());
            alertNotifyReqBO.setTemplateId(smartDispatchTemplateId);
            alertNotifyReqBO.setNotifyType(NotifyTypeEnum.CHANGE_RECEIVER_NOTIFY);
            // 分派审计日志
            auditAssign(incidentId, Sets.newHashSet(newHandleUsers));
            // 推送消息
            alertNotifyService.pushAlertMsgToQueue(alertNotifyReqBO);
            incidentService.addIncidentResponder(newHandleUsers,incidentId);
        } catch (BizException e) {
            log.error("故障id查询不存在,incidentId:{},error:",incidentId,e);
            throw new RuntimeException(e);
        }
        return true;
    }

    /**
     * 重新分派，审计日志
     * @param iid
     * @param newHandleUsers
     */
    private void auditAssign(String iid, Set<String> newHandleUsers) {
        try {
            eventBus.publishEvent(AuditAssign.toAuditAssign(iid, newHandleUsers, AuditAssign.REASSIGN, UserUtil.getUsername()));
        } catch (Exception e) {
            log.info("incident log audit operate error", e);
        }
    }


    private ActiveIncident buildNewLevelActiveIncident(IncidentInfoVO incidentInfoVO) {
        ActiveIncident activeIncident = BeanConvertUtils.convert(incidentInfoVO, ActiveIncident.class);
        return activeIncident;
    }

    private static String buildReceiverStr(Set<String> receiverNameList) {
        StringBuffer stb = new StringBuffer();
        for (String receiverName : receiverNameList) {
            stb.append(String.format(AlertDispatcherConstants.RECEIVER_FORMAT_STR, receiverName));
        }
        return stb.toString();
    }

}
