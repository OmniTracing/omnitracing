package io.omnitracing.alerthub.web.controller;

import io.omnitracing.alerthub.async.EventBus;
import io.omnitracing.alerthub.common.enums.AlertStrategyStatusEnum;
import io.omnitracing.alerthub.handler.DispatchHandler;
import io.omnitracing.alerthub.handler.context.ExchangeContextFactory;
import io.omnitracing.alerthub.model.BaseResponse;
import io.omnitracing.alerthub.repository.domain.AlertStrategyConfigPO;
import io.omnitracing.alerthub.repository.domain.AlertStrategyNotifyUserRelationPO;
import io.omnitracing.alerthub.repository.domain.AlertTemplatePO;
import io.omnitracing.alerthub.service.*;
import io.omnitracing.alerthub.web.ApiRequestSession;
import io.omnitracing.alerthub.web.controller.req.DispatchStrategyConfig;
import io.omnitracing.alerthub.web.controller.req.AlertDispatcherReqVO;
import io.omnitracing.alerthub.web.controller.req.ChangeFollowerReqVO;
import io.omnitracing.alerthub.web.controller.resp.AlertStrategyBaseConfigInfoVO;
import io.omnitracing.alerthub.web.controller.resp.AlertStrategyConfigDetailRespVO;
import io.omnitracing.alerthub.web.controller.resp.AlertStrategyConfigRespVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.List;

/**
 * @create 2023/12/28 20:48
 * @description 告警分派 控制器
 */
@RestController
@RequestMapping("/dispatcher")
@Slf4j
public class AlertDispatcherController {

    @Autowired
    private AlertDispatcherService alertDispatcherService;
    @Autowired
    private AlertStrategyConfigService alertStrategyConfigService;
    @Autowired
    private AlertTemplateService alertTemplateService;
    @Autowired
    private AlertStrategyNotifyUserRelationService alertStrategyNotifyUserRelationService;
    @Autowired
    private DispatchHandler dispatchHandler;
    @Autowired
    private ExchangeContextFactory exchangeContextFactory;
    @Autowired
    private HubAlertSmartDispatchRelationService hubAlertSmartDispatchRelationService;
    @Autowired
    private EventBus eventBus;

    @GetMapping("/list")
    public BaseResponse<List<AlertStrategyConfigRespVO>> list(AlertDispatcherReqVO reqVO) {
        return ApiRequestSession.createResponse(x -> BaseResponse.build(alertDispatcherService.list(reqVO)));
    }

    @PostMapping("/add")
    public BaseResponse<Boolean> add(@RequestBody DispatchStrategyConfig reqVO) {
        return ApiRequestSession.createResponse(x -> BaseResponse.build(alertDispatcherService.add(reqVO)));
    }

    @PostMapping("/update")
    public BaseResponse<Boolean> update(@RequestBody DispatchStrategyConfig reqVO) {
        return ApiRequestSession.createResponse(x->BaseResponse.build(alertDispatcherService.update(reqVO)));
    }

    @GetMapping("/getOne")
    public BaseResponse<AlertStrategyConfigDetailRespVO> getOne(AlertDispatcherReqVO reqVO) {
        return ApiRequestSession.createResponse(x->BaseResponse.build(alertDispatcherService.getOne(reqVO.getStrategyId())));
    }

    @PostMapping("/updateOrderNo")
    public BaseResponse<Boolean> updateOrderNo(@RequestBody AlertDispatcherReqVO reqVO) {
        return ApiRequestSession.createResponse(x->BaseResponse.build(alertDispatcherService.updateOrderNo(reqVO)));
    }

    @PostMapping("/updateStatus")
    public BaseResponse<Boolean> updateStatus(@RequestBody AlertDispatcherReqVO reqVO) {
        return ApiRequestSession.createResponse(x->BaseResponse.build(alertDispatcherService.updateStatus(reqVO)));
    }

    @GetMapping("/getBaseConfig")
    public BaseResponse<AlertStrategyBaseConfigInfoVO> getBaseConfig(AlertDispatcherReqVO reqVO) {
        return ApiRequestSession.createResponse(x->BaseResponse.build(alertDispatcherService.getBaseConfig(reqVO)));
    }

    // TODO 查询模版接口为什么在分派策略的 controller 相对路径下...
    @GetMapping("/queryByTemplateId")
    public BaseResponse<AlertTemplatePO> queryByTemplateId(Long templateId) {
        return ApiRequestSession.createResponse(x->BaseResponse.build(alertTemplateService.queryByTemplateId(templateId)));
    }

    @GetMapping("/queryByGroupId")
    public BaseResponse<List<AlertStrategyConfigPO>> queryByGroupId(Long groupId, @RequestParam(value = "type", defaultValue = "1") Integer type) {
        return ApiRequestSession.createResponse(x -> BaseResponse.build(alertStrategyConfigService.queryByGroupId(groupId, Arrays.asList(AlertStrategyStatusEnum.VALID.getCode()), type)));
    }

    @GetMapping("/queryByStrategyIdAndLevel")
    public BaseResponse<List<AlertStrategyNotifyUserRelationPO>> queryByStrategyIdAndLevel(Long strategyId, Integer level) {
        return ApiRequestSession.createResponse(x->BaseResponse.build(alertStrategyNotifyUserRelationService.queryByStrategyIdAndLevel(strategyId, level)));
    }

    // TODO 还有这些
    @PostMapping("/changeFollower")
    public BaseResponse changeFollower(@RequestBody ChangeFollowerReqVO changeFollowerReqVO) {
        return ApiRequestSession.createResponse(x->BaseResponse.build(alertStrategyNotifyUserRelationService.changeIncidentFollower(changeFollowerReqVO)));
    }

}
