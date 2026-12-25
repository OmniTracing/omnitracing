package io.omnitracing.alerthub.web.controller;

import io.omnitracing.alerthub.model.BaseResponse;
import io.omnitracing.alerthub.service.CommonConfigService;
import io.omnitracing.alerthub.web.ApiRequestSession;
import io.omnitracing.alerthub.web.controller.req.CommonConfigReqVO;
import io.omnitracing.alerthub.web.controller.resp.CommonConfigRespVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * @create 2024/4/3 14:59
 * @description
 */
@RestController
@RequestMapping("/commonConfig")
public class CommonConfigController {

    @Autowired
    private CommonConfigService commonConfigService;

    /**
     * 获取统一配置接口
     *
     * @return
     */
    @PostMapping("/list")
    public BaseResponse<CommonConfigRespVO> list(@RequestBody CommonConfigReqVO commonConfigReqVO) {
        return ApiRequestSession.createResponse(x -> BaseResponse.build(commonConfigService.getConfig(commonConfigReqVO)));
    }
}
