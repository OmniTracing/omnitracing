package io.omnitracing.alerthub.web.controller.openapi;

import io.omnitracing.alerthub.exception.BizException;
import io.omnitracing.alerthub.model.BaseResponse;
import io.omnitracing.alerthub.service.IncidentService;
import io.omnitracing.alerthub.web.ApiRequestSession;
import io.omnitracing.alerthub.web.controller.resp.IncidentInfoVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;

/**
 * 故障管理 OpenApi
 * 通过 header "X-Access-Token" 传递 token，与 apollo 配置 openapi.token 比对通过后放行
 */
@RestController
@RequestMapping("/openapi/incident")
public class OpenApiIncidentController {

    @Resource
    private IncidentService incidentService;

    /**
     * 故障详情（开放接口）
     */
    @GetMapping("/info/{incident_id}")
    public BaseResponse<IncidentInfoVO> info(@PathVariable("incident_id") String incidentId) throws BizException {
        IncidentInfoVO result = incidentService.getIncidentInfo(incidentId);
        return ApiRequestSession.createResponse(id -> BaseResponse.build(result));
    }
}
