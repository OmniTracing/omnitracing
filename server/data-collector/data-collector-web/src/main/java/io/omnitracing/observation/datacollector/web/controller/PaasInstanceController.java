package io.omnitracing.observation.datacollector.web.controller;

import io.omnitracing.common.base.response.BaseResponse;
import io.omnitracing.observation.datacollector.dto.req.PaasInstanceSaveOrUpdateReq;
import io.omnitracing.observation.datacollector.web.service.PaasInstanceService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * paas实例管理
 * @create 2026/6/15 19:56
 */
@RestController
@RequestMapping("/paas/instance")
public class PaasInstanceController {

    @Autowired
    private PaasInstanceService paasInstanceService;

    /**
     * 新增/更新
     * @param req
     * @return
     */
    @PostMapping("/saveOrUpdate")
    public BaseResponse<Boolean> saveOrUpdate(@RequestBody PaasInstanceSaveOrUpdateReq req ) {
        boolean success = paasInstanceService.saveOrUpdate(req);
        return BaseResponse.build(success);
    }
}
