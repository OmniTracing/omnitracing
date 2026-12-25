package io.omnitracing.alerthub.web.controller;

import io.omnitracing.alerthub.common.bo.req.AlertAggregationReqBO;
import io.omnitracing.alerthub.common.bo.resp.AlertChartRespBO;
import io.omnitracing.alerthub.common.bo.resp.AlertIndicatorRespBO;
import io.omnitracing.alerthub.common.constants.AlertDispatcherConstants;
import io.omnitracing.alerthub.model.BasePageData;
import io.omnitracing.alerthub.model.BaseResponse;
import io.omnitracing.alerthub.repository.domain.UserGroupPO;
import io.omnitracing.alerthub.service.AlertAggregationService;
import io.omnitracing.alerthub.service.BusiGroupMemberService;
import io.omnitracing.alerthub.service.UserGroupService;
import io.omnitracing.alerthub.util.AssertUtils;
import io.omnitracing.alerthub.web.controller.req.AlertAggregationReqVO;
import io.omnitracing.alerthub.web.controller.req.EffectAggregationReqVO;
import io.omnitracing.alerthub.web.controller.resp.*;
import io.omnitracing.alerthub.util.BeanConvertUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static io.omnitracing.alerthub.exception.ValidationErrorCode.PARAM_ERROR;


/**
 * @create 2024/2/26 16:09
 * @description 效能平台那边的数据统计面板接口
 */
@Slf4j
@RestController
@RequestMapping("/efficiency/aggregation")
public class EfficiencyAggregationController {

    @Autowired
    private AlertAggregationService alertAggregationService;
    @Autowired
    private UserGroupService userGroupService;
    @Autowired
    private BusiGroupMemberService busiGroupMemberService;

    @GetMapping("/queryChartData")
    public BaseResponse<AlertChartRespVO> queryChartData(EffectAggregationReqVO effectAggregationReqVO) {
        checkBaseParam(effectAggregationReqVO);
        AlertAggregationReqBO alertAggregationReqBO = BeanConvertUtils.convert(effectAggregationReqVO, AlertAggregationReqBO.class);
        this.convertBizGroupId(effectAggregationReqVO, alertAggregationReqBO);
        AlertChartRespBO alertChartRespBO = alertAggregationService.queryChartData(alertAggregationReqBO);
        return BaseResponse.build(BeanConvertUtils.convert(alertChartRespBO, AlertChartRespVO.class));
    }

    @GetMapping("/queryIndicatorData")
    public BaseResponse<List<AlertIndicatorRespVO>> queryIndicatorData(EffectAggregationReqVO effectAggregationReqVO) {
        checkBaseParam(effectAggregationReqVO);
        AlertAggregationReqBO alertAggregationReqBO = BeanConvertUtils.convert(effectAggregationReqVO, AlertAggregationReqBO.class);
        this.convertBizGroupId(effectAggregationReqVO, alertAggregationReqBO);
        List<AlertIndicatorRespBO> alertIndicatorRespBOS = alertAggregationService.queryIndicatorData(alertAggregationReqBO);
        return BaseResponse.build(BeanConvertUtils.convertList(alertIndicatorRespBOS, AlertIndicatorRespVO.class));
    }

    @GetMapping("/queryUserIndicator")
    public BaseResponse<BasePageData<AlertUserIndicatorRespVO>> queryUserIndicator(EffectAggregationReqVO effectAggregationReqVO) {
        checkBaseParam(effectAggregationReqVO);
        AlertAggregationReqBO alertAggregationReqBO = BeanConvertUtils.convert(effectAggregationReqVO, AlertAggregationReqBO.class);
        this.convertUserGroupId(effectAggregationReqVO, alertAggregationReqBO);
        BasePageData<AlertUserIndicatorRespVO> alertIndicatorRespBOS = alertAggregationService.queryUserIndicator(alertAggregationReqBO);
        return BaseResponse.build(alertIndicatorRespBOS);
    }

    @GetMapping("/queryUserGroup")
    public BaseResponse<List<UserGroupVO>> queryUserGroup() {
        List<UserGroupPO> userGroupPOS = userGroupService.queryAll();
        List<UserGroupVO> resultList = new ArrayList<>();
        for (UserGroupPO userGroupPO : userGroupPOS) {
            UserGroupVO userGroupVO = BeanConvertUtils.convert(userGroupPO, UserGroupVO.class);
            userGroupVO.setGroupId(userGroupPO.getQywxGroupId());
            resultList.add(userGroupVO);
        }
        return BaseResponse.build(resultList);
    }

    //查询服务成功率
    @GetMapping("/queryAvailabilityRatio")
    public BaseResponse<BasePageData<ServiceAvailabilityRatioRespVO>> queryServiceAvailabilityRatio(EffectAggregationReqVO effectAggregationReqVO) {
        checkBaseParam(effectAggregationReqVO);
        AlertAggregationReqBO alertAggregationReqBO = BeanConvertUtils.convert(effectAggregationReqVO, AlertAggregationReqBO.class);
        this.convertBizGroupId(effectAggregationReqVO, alertAggregationReqBO);
        return BaseResponse.build(alertAggregationService.queryAvailabilityRatio(alertAggregationReqBO));
    }

    /**
     * 效能平台那边传递过来的id比较特别，要先做一层转译
     *
     * @param effectAggregationReqVO
     * @param alertAggregationReqBO
     */
    private void convertBizGroupId(EffectAggregationReqVO effectAggregationReqVO, AlertAggregationReqBO alertAggregationReqBO) {
        //具体业务组的查询
        if (AlertDispatcherConstants.ALL_GROUP_USER.equals(effectAggregationReqVO.getGroupId())) {
            alertAggregationReqBO.setAllGroupQuery(true);
        } else {
            //企业微信组id -》业务组id，一个团队可能包含多个业务组
            List<Long> bizGroupIdList = busiGroupMemberService.transformBizGroupId(effectAggregationReqVO.getGroupId());
            AssertUtils.isNotEmpty(bizGroupIdList, "业务组id查询为空");
            alertAggregationReqBO.setBizGroupIdList(bizGroupIdList);
        }
    }

    /**
     * 用户组id转换
     *
     * @param effectAggregationReqVO
     * @param alertAggregationReqBO
     */
    private void convertUserGroupId(EffectAggregationReqVO effectAggregationReqVO, AlertAggregationReqBO alertAggregationReqBO) {
        //具体业务组的查询
        if (AlertDispatcherConstants.ALL_GROUP_USER.equals(effectAggregationReqVO.getGroupId())) {
            alertAggregationReqBO.setAllGroupQuery(true);
        } else {
            UserGroupPO userGroupPO = userGroupService.queryByQywxGroupId(effectAggregationReqVO.getGroupId());
            AssertUtils.isNotNull(userGroupPO, "用户组查询为空,groupId:" + effectAggregationReqVO.getGroupId());
            alertAggregationReqBO.setUserGroupIdList(Arrays.asList(Long.valueOf(userGroupPO.getId())));
            alertAggregationReqBO.setAllGroupQuery(false);
        }
    }

    private void checkBaseParam(EffectAggregationReqVO effectAggregationReqVO) {
        AssertUtils.isNotNull(effectAggregationReqVO,PARAM_ERROR.getMessage());
        AssertUtils.isNotNull(effectAggregationReqVO.getGroupId(), "groupId不能为空");
        AssertUtils.isNotNull(effectAggregationReqVO.getSource(), "source不能为空");
    }

}
