package io.omnitracing.alerthub.web.controller;

import io.omnitracing.alerthub.common.bo.req.AlertAggregationReqBO;
import io.omnitracing.alerthub.common.bo.resp.AlertChartRespBO;
import io.omnitracing.alerthub.common.bo.resp.AlertIndicatorRespBO;
import io.omnitracing.alerthub.common.constants.AlertDispatcherConstants;
import io.omnitracing.alerthub.model.BasePageData;
import io.omnitracing.alerthub.model.BaseResponse;
import io.omnitracing.alerthub.repository.domain.BusiGroupMemberPO;
import io.omnitracing.alerthub.service.AlertAggregationService;
import io.omnitracing.alerthub.service.BusiGroupMemberService;
import io.omnitracing.alerthub.service.UserGroupService;
import io.omnitracing.alerthub.util.AssertUtils;
import io.omnitracing.alerthub.web.controller.req.AlertAggregationReqVO;
import io.omnitracing.alerthub.web.controller.resp.*;
import io.omnitracing.alerthub.util.BeanConvertUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static io.omnitracing.alerthub.exception.ValidationErrorCode.PARAM_ERROR;

/**
 * @create 2024/3/15 11:48
 * @description alertHub统计图controller
 */
@RestController
@RequestMapping("/aggregation")
public class AlertHubAggregationController {

    @Autowired
    private AlertAggregationService alertAggregationService;
    @Autowired
    private UserGroupService userGroupService;
    @Autowired
    private BusiGroupMemberService busiGroupMemberService;

    //柱状图，饼状图统计
    @GetMapping("/queryChartData")
    public BaseResponse<AlertChartRespVO> queryChartData(AlertAggregationReqVO alertAggregationReqVO) {
        checkBaseParam(alertAggregationReqVO);
        AlertAggregationReqBO queryBO = convertFromAlertAggregationReqBO(alertAggregationReqVO);
        AlertChartRespBO alertChartRespBO = alertAggregationService.queryChartData(queryBO);
        return BaseResponse.build(BeanConvertUtils.convert(alertChartRespBO, AlertChartRespVO.class));
    }

    //业务组维度的mttr，mttd，mtta指标
    @GetMapping("/queryIndicatorData")
    public BaseResponse<List<AlertIndicatorRespVO>> queryIndicatorData(AlertAggregationReqVO alertAggregationReqVO) {
        checkBaseParam(alertAggregationReqVO);
        AlertAggregationReqBO alertAggregationReqBO = convertFromAlertAggregationReqBO(alertAggregationReqVO);
        List<AlertIndicatorRespBO> alertIndicatorRespBOS = alertAggregationService.queryIndicatorData(alertAggregationReqBO);
        return BaseResponse.build(BeanConvertUtils.convertList(alertIndicatorRespBOS, AlertIndicatorRespVO.class));
    }

    //用户维度的mttr，mttd，mtta指标
    @GetMapping("/queryUserIndicator")
    public BaseResponse<BasePageData<AlertUserIndicatorRespVO>> queryUserIndicator(AlertAggregationReqVO alertAggregationReqVO) {
        checkBaseParam(alertAggregationReqVO);
        AlertAggregationReqBO alertAggregationReqBO = convertFromAlertAggregationReqBO(alertAggregationReqVO);
        this.transformUserGroupIdList(alertAggregationReqBO);
        BasePageData<AlertUserIndicatorRespVO> alertIndicatorRespBOS = alertAggregationService.queryUserIndicator(alertAggregationReqBO);
        return BaseResponse.build(alertIndicatorRespBOS);
    }

    private void transformUserGroupIdList(AlertAggregationReqBO alertAggregationReqBO) {
        List<BusiGroupMemberPO> busiGroupMemberPOS = busiGroupMemberService.queryInBizGroupIds(alertAggregationReqBO.getBizGroupIdList());
        alertAggregationReqBO.setUserGroupIdList(busiGroupMemberPOS.stream().map(BusiGroupMemberPO::getUserGroupId).distinct().collect(Collectors.toList()));
    }


    //查询服务维度的服务可用率，dubbo接口可用率，http接口可用率
    @GetMapping("/queryAvailabilityRatio")
    public BaseResponse<BasePageData<ServiceAvailabilityRatioRespVO>> queryAvailabilityRatio(AlertAggregationReqVO alertAggregationReqVO) {
        checkBaseParam(alertAggregationReqVO);
        AlertAggregationReqBO alertAggregationReqBO = convertFromAlertAggregationReqBO(alertAggregationReqVO);
        return BaseResponse.build(alertAggregationService.queryAvailabilityRatio(alertAggregationReqBO));
    }

    //查看数量最多的告警类型
    @GetMapping("/queryTopKAlert")
    public BaseResponse<List<TopFreqAlertRespVO>> queryTopFreqAlert(AlertAggregationReqVO alertAggregationReqVO) {
        checkBaseParam(alertAggregationReqVO);
        AssertUtils.isNotNull(alertAggregationReqVO.getPageSize(),"页面大小不能为空");
        return BaseResponse.build(alertAggregationService.queryTopFreqAlert(alertAggregationReqVO));
    }

    /**
     * 请求BO的转换
     *
     * @param alertAggregationReqVO
     * @return
     */
    private static AlertAggregationReqBO convertFromAlertAggregationReqBO(AlertAggregationReqVO alertAggregationReqVO) {
        AlertAggregationReqBO queryBO = BeanConvertUtils.convert(alertAggregationReqVO, AlertAggregationReqBO.class);
        if(AlertDispatcherConstants.ALL_GROUP_USER.equals(alertAggregationReqVO.getBizGroupId())) {
            queryBO.setAllGroupQuery(true);
        } else {
            queryBO.setBizGroupIdList(Arrays.asList(Long.valueOf(alertAggregationReqVO.getBizGroupId())));
        }
        return queryBO;
    }

    /**
     * 参数校验
     *
     * @param alertAggregationReqVO
     */
    private void checkBaseParam(AlertAggregationReqVO alertAggregationReqVO) {
        AssertUtils.isNotNull(alertAggregationReqVO,PARAM_ERROR.getMessage());
        AssertUtils.isNotNull(alertAggregationReqVO.getBizGroupId(), "bizGroupId不能为空");
        AssertUtils.isNotNull(alertAggregationReqVO.getSource(), "source不能为空");
    }

}
