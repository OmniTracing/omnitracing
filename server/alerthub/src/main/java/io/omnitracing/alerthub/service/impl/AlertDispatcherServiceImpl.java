package io.omnitracing.alerthub.service.impl;

import com.alibaba.fastjson.JSON;
import io.omnitracing.alerthub.common.enums.AlertChannelEnum;
import io.omnitracing.alerthub.common.enums.AlertStrategyStatusEnum;
import io.omnitracing.alerthub.common.enums.AlertUpgradeTypeEnum;
import io.omnitracing.alerthub.common.enums.DispatcherTypeEnum;
import io.omnitracing.alerthub.config.ApolloApplicationConfig;
import io.omnitracing.alerthub.repository.domain.*;
import io.omnitracing.alerthub.repository.mapper.AlertStrategyConfigMapper;
import io.omnitracing.alerthub.service.*;
import io.omnitracing.alerthub.util.AlertDispatchScriptUtils;
import io.omnitracing.alerthub.util.AssertUtils;
import io.omnitracing.alerthub.util.UidGenerator;
import io.omnitracing.alerthub.util.UserUtil;
import io.omnitracing.alerthub.web.controller.req.DispatchStrategyConfig;
import io.omnitracing.alerthub.web.controller.req.AlertDispatcherReqVO;
import io.omnitracing.alerthub.web.controller.req.DispatchStepsConfig;
import io.omnitracing.alerthub.web.controller.resp.*;
import io.omnitracing.alerthub.util.BeanConvertUtils;
import io.omnitracing.alerthub.util.DateUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import com.baomidou.mybatisplus.core.toolkit.CollectionUtils;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

import static io.omnitracing.alerthub.exception.ValidationErrorCode.PARAM_ERROR;

/**
 * @create 2024/1/2 20:06
 * @description
 */
@Slf4j
@Service
public class AlertDispatcherServiceImpl implements AlertDispatcherService {

    @Autowired
    private AlertStrategyConfigService alertStrategyConfigService;
    @Autowired
    private AlertStrategyNotifyUserRelationService alertStrategyNotifyUserRelationService;
    @Autowired
    private UserService userService;
    @Autowired
    private AlertTemplateService alertTemplateService;
    @Autowired
    private ApolloApplicationConfig apolloApplicationConfig;
    @Autowired
    private AlertTemplateBizGroupService alertTemplateBizGroupService;
    @Autowired
    private UserGroupService userGroupService;
    @Autowired
    private UserGroupMemberService userGroupMemberService;
    @Autowired
    private AlertStrategyConfigMapper alertStrategyConfigMapper;

    @Autowired
    private DutyScheduleService dutyScheduleService;

    @Override
    public List<AlertStrategyConfigRespVO> list(AlertDispatcherReqVO alertDispatcherListReqVO) {
        Long groupId = alertDispatcherListReqVO.getGroupId();
        AssertUtils.isNotNull(groupId, PARAM_ERROR.getMessage());
        List<AlertStrategyConfigPO> resultList = alertStrategyConfigService.queryByGroupId(groupId, Arrays.asList(
                AlertStrategyStatusEnum.VALID.getCode(),
                AlertStrategyStatusEnum.WAITING_PUBLISH.getCode()),
                alertDispatcherListReqVO.getType()
        );
        if (CollectionUtils.isEmpty(resultList)) {
            return Collections.emptyList();
        }
        List<AlertStrategyConfigRespVO> respVOS = new ArrayList<>();
        for (AlertStrategyConfigPO alertStrategyConfigPO : resultList) {
            AlertStrategyConfigRespVO respVO = BeanConvertUtils.convert(alertStrategyConfigPO, AlertStrategyConfigRespVO.class);
            respVO.setUpdateAt(DateUtil.formatDate(alertStrategyConfigPO.getUpdateAt()));
            respVOS.add(respVO);
        }
        return respVOS;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean add(DispatchStrategyConfig reqVO) {
        this.dispatcherUpgradeParamCheck(reqVO);
        Long strategyId = UidGenerator.genRandomID();

        // TODO  orderNo 执行顺序设置可能存在并发问题
        Integer orderNo = alertStrategyConfigService.queryMaxOrderNo(reqVO.getGroupId(), reqVO.getType());

        reqVO.setStrategyId(strategyId);
        reqVO.setOrderNo(orderNo + 1);
        reqVO.setStatus(AlertStrategyStatusEnum.WAITING_PUBLISH.getCode());


        AlertStrategyConfigPO newConfigPO = convertFromAlertDispatcherEditReqVO(reqVO);

        String username = UserUtil.getUsername();
        newConfigPO.setExtJson(JSON.toJSONString(reqVO));
        newConfigPO.setCreateBy(username);
        newConfigPO.setUpdateBy(username);

        alertStrategyConfigService.addOne(newConfigPO);

        List<AlertStrategyNotifyUserRelationPO> userRelationPOS = convertFromAlertDispatcherUpgradeReqVOS(reqVO.getStepsConfigs(), strategyId);
        alertStrategyNotifyUserRelationService.batchInsert(userRelationPOS);



        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Boolean update(DispatchStrategyConfig reqVO) {
        // 不允许更改类型
        reqVO.setType(null);

        this.dispatcherUpgradeParamCheck(reqVO);

        AssertUtils.isNotNull(reqVO.getOrderNo(), PARAM_ERROR.getMessage());
        AssertUtils.isNotNull(reqVO.getStrategyId(), PARAM_ERROR.getMessage());

        AlertStrategyConfigPO alertStrategyConfigPO = alertStrategyConfigService.queryByStrategyId(reqVO.getStrategyId());
        AssertUtils.isNotNull(alertStrategyConfigPO, "策略id参数异常,strategyId is " + reqVO.getStrategyId());


        long strategyId = reqVO.getStrategyId();

        reqVO.setStatus(alertStrategyConfigPO.getStatus());

        AlertStrategyConfigPO newConfigPO = convertFromAlertDispatcherEditReqVO(reqVO);

        newConfigPO.setExtJson(JSON.toJSONString(reqVO));
        newConfigPO.setUpdateBy(UserUtil.getUsername());
        newConfigPO.setGroupId(alertStrategyConfigPO.getGroupId());
        alertStrategyConfigService.updateByStrategyId(newConfigPO);
        List<AlertStrategyNotifyUserRelationPO> userRelationPOS = convertFromAlertDispatcherUpgradeReqVOS(reqVO.getStepsConfigs(), strategyId);
        alertStrategyNotifyUserRelationService.deleteByStrategyId(strategyId);
        alertStrategyNotifyUserRelationService.batchInsert(userRelationPOS);
        return true;
    }

    // TODO 调整参数校验逻辑
    private void dispatcherUpgradeParamCheck(DispatchStrategyConfig reqVO) {
        AssertUtils.isNotNull(reqVO.getGroupId(), PARAM_ERROR.getMessage());
        AssertUtils.isNotEmpty(reqVO.getStepsConfigs(), PARAM_ERROR.getMessage());

        for (DispatchStepsConfig stepConf : reqVO.getStepsConfigs()) {
//            AssertUtils.isNotEmpty(stepConf.getAlertChannelList(), PARAM_ERROR.getMessage());
            //如果没有填写，赋予默认值
            if (stepConf.getAlertUpgradeType() == null) {
                stepConf.setAlertUpgradeType(AlertUpgradeTypeEnum.NOT_CLOSE.getCode());
            }
            if (stepConf.getHandleTimeLimit() == null) {
                stepConf.setHandleTimeLimit(30);
            }
        }
    }

    /**
     * 生成告警关联对象集合
     *
     * @param alertDispatcherUpgradeReqVOS
     * @param strategyId
     * @return
     */
    private List<AlertStrategyNotifyUserRelationPO> convertFromAlertDispatcherUpgradeReqVOS(List<DispatchStepsConfig> alertDispatcherUpgradeReqVOS, Long strategyId) {
        List<AlertStrategyNotifyUserRelationPO> userRelationPOS = new ArrayList<>();
        int level = 1;
        String username = UserUtil.getUsername();
        for (DispatchStepsConfig stepsConfig : alertDispatcherUpgradeReqVOS) {
            //组装每个分派级别关联的 告警人 以及 业务组下的人
            Set<Long> userIdSet = new HashSet<>();
            if(CollectionUtils.isNotEmpty(stepsConfig.getUserIdList())) {
                userIdSet.addAll(stepsConfig.getUserIdList());
            }
            List<UserGroupMemberPO> userGroupMemberPOS = userGroupMemberService.queryInGroupId(stepsConfig.getGroupIdList());
            if (CollectionUtils.isNotEmpty(userGroupMemberPOS)) {
                userIdSet.addAll(userGroupMemberPOS.stream().map(UserGroupMemberPO::getUserId).collect(Collectors.toSet()));
            }

            for (Long userId : userIdSet) {
                Set<Integer> alertChannelList = stepsConfig.getAlertChannelList();
                for (Integer alertChannel : alertChannelList) {
                    AlertStrategyNotifyUserRelationPO userRelationPO = new AlertStrategyNotifyUserRelationPO();
                    userRelationPO.setUserId(userId);
                    userRelationPO.setCreateBy(username);
                    userRelationPO.setStrategyId(strategyId);
                    userRelationPO.setAlertChannel(alertChannel);
                    userRelationPO.setLevel(level);
                    if(stepsConfig.isSmart()) {
                        userRelationPO.setDispatcherType(DispatcherTypeEnum.SMART.getCode());
                    } else {
                        userRelationPO.setDispatcherType(DispatcherTypeEnum.MANUAL.getCode());
                    }
                    userRelationPO.setAlertUpgradeType(stepsConfig.getAlertUpgradeType());
                    userRelationPO.setHandleTimeLimit(stepsConfig.getHandleTimeLimit());
                    userRelationPOS.add(userRelationPO);
                }
            }
            level++;
        }
        return userRelationPOS;
    }

    private AlertStrategyConfigPO convertFromAlertDispatcherEditReqVO(DispatchStrategyConfig reqVO) {
        AlertStrategyConfigPO alertStrategyConfigPO = BeanConvertUtils.convert(reqVO, AlertStrategyConfigPO.class);
        //生成velocity脚本
        String scriptContent = AlertDispatchScriptUtils.buildDispatchScript(reqVO.getDayOfWeekEditItemList(), reqVO.getAlertDispatcherRuleItemList());
        alertStrategyConfigPO.setStrategyScript(scriptContent);
        alertStrategyConfigPO.setGroupId(Long.valueOf(reqVO.getGroupId()));
        alertStrategyConfigPO.setCreateAt(new Date());
        return alertStrategyConfigPO;
    }

    @Override
    public AlertStrategyConfigDetailRespVO getOne(Long strategyId) {
        AssertUtils.isNotNull(strategyId, PARAM_ERROR.getMessage());
        AlertStrategyConfigPO alertStrategyConfigPO = alertStrategyConfigService.queryByStrategyId(strategyId);
        return JSON.parseObject(alertStrategyConfigPO.getExtJson(), AlertStrategyConfigDetailRespVO.class);
    }

    @Override
    public Boolean updateStatus(AlertDispatcherReqVO alertDispatcherReqVO) {
        AssertUtils.isNotNull(alertDispatcherReqVO.getStrategyId(), PARAM_ERROR.getMessage());
        AssertUtils.isNotNull(alertDispatcherReqVO.getStatus(), PARAM_ERROR.getMessage());
        AlertStrategyConfigPO alertStrategyConfigPO = BeanConvertUtils.convert(alertDispatcherReqVO, AlertStrategyConfigPO.class);
        alertStrategyConfigPO.setUpdateBy(UserUtil.getUsername());
        alertStrategyConfigPO.setGroupId(alertDispatcherReqVO.getGroupId());
        return alertStrategyConfigService.updateByStrategyId(alertStrategyConfigPO);
    }

    @Override
    public Boolean updateOrderNo(AlertDispatcherReqVO alertDispatcherReqVO) {
        AssertUtils.isNotEmpty(alertDispatcherReqVO.getStrategyIdList(), PARAM_ERROR.getMessage());
        AssertUtils.isNotNull(alertDispatcherReqVO.getGroupId(), PARAM_ERROR.getMessage());
        List<Long> newOrderStrategyIdList = alertDispatcherReqVO.getStrategyIdList();
        List<AlertStrategyConfigPO> alertStrategyConfigPOList = alertStrategyConfigService.queryByGroupId(alertDispatcherReqVO.getGroupId(), Arrays.asList(
                        AlertStrategyStatusEnum.WAITING_PUBLISH.getCode(),
                        AlertStrategyStatusEnum.VALID.getCode()
                ),
                alertDispatcherReqVO.getType());
        List<Long> originStrategyConfigIdList = alertStrategyConfigPOList.stream().map(AlertStrategyConfigPO::getStrategyId).collect(Collectors.toList());
        for (Long strategyId : newOrderStrategyIdList) {
            AssertUtils.isTrue(originStrategyConfigIdList.contains(strategyId), "策略id有误");
        }
        Map<Long, AlertStrategyConfigPO> strategyConfigPOMap = alertStrategyConfigPOList.stream().collect(Collectors.toMap(AlertStrategyConfigPO::getStrategyId, item -> item));
        for (int i = 0; i < newOrderStrategyIdList.size(); i++) {
            int order = i + 1;
            long strategyId = newOrderStrategyIdList.get(i);
            AlertStrategyConfigPO oldStrategyConfig = strategyConfigPOMap.get(strategyId);
            AlertStrategyConfigPO updateConfig = new AlertStrategyConfigPO();
            updateConfig.setStrategyId(strategyId);
            updateConfig.setGroupId(alertDispatcherReqVO.getGroupId());
            updateConfig.setOrderNo(order);
            //前端回显时候展示顺序也要更新
            DispatchStrategyConfig alertDispatcherEditReqVO = JSON.parseObject(oldStrategyConfig.getExtJson(), DispatchStrategyConfig.class);
            alertDispatcherEditReqVO.setOrderNo(order);
            updateConfig.setExtJson(JSON.toJSONString(alertDispatcherEditReqVO));
            //todo batch update
            alertStrategyConfigService.updateByStrategyId(updateConfig);
        }
        return true;
    }

    @Override
    public AlertStrategyBaseConfigInfoVO getBaseConfig(AlertDispatcherReqVO reqVO) {
        List<UserPO> userPOS = userService.queryAllUser();
        List<UserGroupPO> userGroupPOS = userGroupService.queryAll();
        //平滑发布
        Long currentBizGroupId = reqVO.getGroupId() != null ? reqVO.getGroupId() : -1L;
        List<AlertTemplatePO> alertTemplatePOList = alertTemplateService.queryByProjectId(UserUtil.getProjectId());
        AlertStrategyBaseConfigInfoVO respVO = new AlertStrategyBaseConfigInfoVO();
        respVO.setUserGroupList(userGroupPOS.stream().map(userGroupPO -> new SelectionItemVO(userGroupPO.getName(), userGroupPO.getId())).collect(Collectors.toList()));
        respVO.setTemplateList(alertTemplatePOList.stream().map(templatePO -> new SelectionItemVO(templatePO.getTemplateName(), templatePO.getId())).collect(Collectors.toList()));
        respVO.setUserList(userPOS.stream().map(userPO -> new SelectionItemVO(userPO.getUsername(), userPO.getId())).collect(Collectors.toList()));
        respVO.setSingleChannelList(AlertChannelEnum.getSingleChannels());
        respVO.setGroupChannelList(AlertChannelEnum.getGroupChannels());
        respVO.setOperateList(JSON.parseArray(apolloApplicationConfig.getAlertHubOperateLabelKey(), SelectionItemVO.class));
        // 值班信息
        List<HubDutySchedulePO> scheduleList = dutyScheduleService.listLastSchedule(currentBizGroupId);
        if (CollectionUtils.isNotEmpty(scheduleList)) {
            respVO.setDutyScheduleList(scheduleList.stream().map(dutySchedulePO -> new SelectionItemVO(dutySchedulePO.getName(), dutySchedulePO.getId())).collect(Collectors.toList()));
        }
        return respVO;
    }

}
