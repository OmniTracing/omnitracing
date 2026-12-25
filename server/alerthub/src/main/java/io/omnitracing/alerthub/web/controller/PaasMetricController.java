package io.omnitracing.alerthub.web.controller;

import io.omnitracing.alerthub.model.BaseResponse;
import io.omnitracing.alerthub.service.PaasMetricService;
import io.omnitracing.alerthub.web.ApiRequestSession;
import io.omnitracing.alerthub.web.controller.resp.PaasMetricMapDTO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Paas指标相关
 *
 * @create 2025/3/3 15:47
 */
@RestController
@RequestMapping("/paasMetric")
public class PaasMetricController {

    @Autowired
    private PaasMetricService paasMetricService;

    /**
     * 查询指标
     *
     * @return
     */
    @RequestMapping("/metrics")
    public BaseResponse<List<PaasMetricMapDTO>> queryMetric() {
        List<PaasMetricMapDTO> list = paasMetricService.listMetriMapByPaasType();
        return ApiRequestSession.createResponse(o -> BaseResponse.build(list));
    }

}
