package io.omnitracing.alerthub.web.controller;

import io.omnitracing.alerthub.common.enums.AlertTemplateEditTypeEnum;
import io.omnitracing.alerthub.model.BasePageData;
import io.omnitracing.alerthub.model.BaseResponse;
import io.omnitracing.alerthub.repository.domain.AlertTemplatePO;
import io.omnitracing.alerthub.service.AlertTemplateService;
import io.omnitracing.alerthub.util.AssertUtils;
import io.omnitracing.alerthub.web.ApiRequestSession;
import io.omnitracing.alerthub.web.controller.req.AlertTemplateReqVO;
import io.omnitracing.alerthub.web.controller.resp.AlertTemplateEditReqVO;
import io.omnitracing.alerthub.web.controller.resp.AlertTemplateVisualizationRespVO;
import io.omnitracing.alerthub.web.controller.resp.AlertTemplateRespVO;
import io.omnitracing.alerthub.util.BeanConvertUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;



/**
 * @create 2024/1/18 18:50
 * @description
 */
@RestController
@RequestMapping("/template")
@Slf4j
public class AlertTemplateController {

    @Autowired
    private AlertTemplateService alertTemplateService;

    @PostMapping("/add")
    public BaseResponse<Long> add(@RequestBody AlertTemplateReqVO alertTemplateReqVO) {
        if (AlertTemplateEditTypeEnum.VISUALIZATION.getCode().equals(alertTemplateReqVO.getEditType())) {
            AlertTemplateEditReqVO editReq = alertTemplateReqVO.getVisualizationReq();
            AssertUtils.isNotNull(editReq,"可视化编辑请求参数异常");
            alertTemplateReqVO.setTransformRule(alertTemplateService.convertToTemplateBody(editReq));
        }
        AlertTemplatePO alertTemplatePO = BeanConvertUtils.convert(alertTemplateReqVO, AlertTemplatePO.class);
        return ApiRequestSession.createResponse(x -> BaseResponse.build(alertTemplateService.addOne(alertTemplatePO)));
    }

    @PostMapping("/update")
    public BaseResponse<Boolean> update(@RequestBody AlertTemplateReqVO alertTemplateReqVO) {
        if (AlertTemplateEditTypeEnum.VISUALIZATION.getCode().equals(alertTemplateReqVO.getEditType())) {
            AlertTemplateEditReqVO editReq = alertTemplateReqVO.getVisualizationReq();
            AssertUtils.isNotNull(editReq,"可视化编辑请求参数异常");
            alertTemplateReqVO.setTransformRule(alertTemplateService.convertToTemplateBody(editReq));
        }
        AlertTemplatePO alertTemplatePO = BeanConvertUtils.convert(alertTemplateReqVO, AlertTemplatePO.class);
        return ApiRequestSession.createResponse(x -> BaseResponse.build(alertTemplateService.updateOneById(alertTemplatePO)));
    }

    @GetMapping("/list")
    public BaseResponse<BasePageData<AlertTemplateRespVO>> list(AlertTemplateReqVO alertTemplateReqVO) {
        return ApiRequestSession.createResponse(x -> BaseResponse.build(alertTemplateService.list(alertTemplateReqVO)));
    }

    @GetMapping("/detail")
    public BaseResponse<AlertTemplateRespVO> detail(AlertTemplateReqVO alertTemplateReqVO) {
        AssertUtils.isNotNull(alertTemplateReqVO.getId(),"id不能为空");
        return ApiRequestSession.createResponse(x -> BaseResponse.build(alertTemplateService.detail(alertTemplateReqVO)));
    }

    @PostMapping("/removeById")
    public BaseResponse<Boolean> removeById(@RequestBody AlertTemplateReqVO alertTemplateReqVO) {
        return ApiRequestSession.createResponse(x -> BaseResponse.build(alertTemplateService.removeOneById(alertTemplateReqVO.getId())));
    }

    @PostMapping("/mockNotify")
    public BaseResponse<Boolean> mockNotify(@RequestBody AlertTemplateReqVO alertTemplateReqVO) {
        return ApiRequestSession.createResponse(x -> BaseResponse.build(alertTemplateService.mockNotify(alertTemplateReqVO)));
    }

    //获取模版的配置属性
    @GetMapping("/getTemplateProperties")
    public BaseResponse<AlertTemplateVisualizationRespVO> getTemplateProperties() {
        AlertTemplateVisualizationRespVO preVariables = alertTemplateService.getTemplateProperties();
        return ApiRequestSession.createResponse(x-> BaseResponse.build(preVariables));
    }


}
