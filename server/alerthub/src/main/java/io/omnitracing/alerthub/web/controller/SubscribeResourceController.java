package io.omnitracing.alerthub.web.controller;

import io.omnitracing.alerthub.common.enums.ResourceTypeEnum;
import io.omnitracing.alerthub.model.BasePageResponse;
import io.omnitracing.alerthub.model.BaseResponse;
import io.omnitracing.alerthub.service.SubscribeResourceService;
import io.omnitracing.alerthub.util.AssertUtils;
import io.omnitracing.alerthub.util.UserUtil;
import io.omnitracing.alerthub.web.controller.resp.LabelsSelectionRespVO;
import io.omnitracing.alerthub.web.controller.resp.SubscribeResourceReqVO;
import io.omnitracing.alerthub.web.controller.resp.SubscribeResourceRespVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;

import static io.omnitracing.alerthub.exception.ValidationErrorCode.PARAM_ERROR;

/**
 * @create 2024/4/9 10:57
 * @description 资源管理控制器
 */
@RestController
@RequestMapping("/subscribe/resource")
public class SubscribeResourceController {

    @Autowired
    private SubscribeResourceService subscribeResourceService;

    @GetMapping("/resourceType")
    public BaseResponse<List<LabelsSelectionRespVO>> listResourceType() {
        List<LabelsSelectionRespVO> dataList = new ArrayList<>();
        for (ResourceTypeEnum value : ResourceTypeEnum.values()) {
            dataList.add(new LabelsSelectionRespVO(value.name(),value.getDesc()));
        }
        return BaseResponse.build(dataList);
    }

    @GetMapping("/resourceName")
    public BaseResponse<List<String>> labelsType(String resourceType) {
        ResourceTypeEnum resourceTypeEnum = ResourceTypeEnum.of(resourceType);
        AssertUtils.isNotNull(resourceTypeEnum,PARAM_ERROR.getMessage());
        return subscribeResourceService.labelsType(resourceTypeEnum);
    }

    @GetMapping("/list")
    public BasePageResponse<SubscribeResourceRespVO> list(SubscribeResourceReqVO subscribeResourceReqVO) {
        return subscribeResourceService.list(subscribeResourceReqVO);
    }

    @GetMapping("/queryMySubscribe")
    public BasePageResponse<SubscribeResourceRespVO> queryMySubscribe(SubscribeResourceReqVO subscribeResourceReqVO) {
        subscribeResourceReqVO.setUserId(UserUtil.getUserId());
        return subscribeResourceService.queryMySubscribe(subscribeResourceReqVO);
    }

    @PostMapping("/doSubscribe")
    public BaseResponse<Boolean> subscribe(@RequestBody SubscribeResourceReqVO subscribeResourceReqVO) {
        subscribeResourceReqVO.setUserId(UserUtil.getUserId());
        return subscribeResourceService.subscribe(subscribeResourceReqVO);
    }

    @PostMapping("/unSubscribe")
    public BaseResponse<Boolean> unSubscribe(@RequestBody SubscribeResourceReqVO subscribeResourceReqVO) {
        return subscribeResourceService.unSubscribe(subscribeResourceReqVO);
    }
}
