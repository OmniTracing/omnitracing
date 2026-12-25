package io.omnitracing.alerthub.web.controller;

import io.omnitracing.alerthub.model.BaseResponse;
import io.omnitracing.alerthub.service.RelationSvrPaasService;
import io.omnitracing.alerthub.web.ApiRequestSession;
import io.omnitracing.alerthub.web.controller.resp.ServicePaasMappingVO;
import io.omnitracing.alerthub.client.datacollector.dto.req.RelationSvrPaasSaveReq;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * paas实例跟服务的映射关系
 *
 * @create 2025/3/3 16:09
 */
@RestController
@RequestMapping("/relationSvrPaas")
public class RelationSvrPaasController {

    @Autowired
    private RelationSvrPaasService relationSvrPaasService;

    /**
     * 保存paas实例跟服务的关系
     *
     * @param req
     * @return
     */
    @PostMapping("/save")
    public BaseResponse<Boolean> save(@RequestBody RelationSvrPaasSaveReq req) {
        relationSvrPaasService.save(req);
        return ApiRequestSession.createResponse(o -> BaseResponse.build(true));
    }

    /**
     * 通过业务组ID查询所有的服务映射关系
     *
     * @return
     */
    @RequestMapping("/listServiceMap")
    public BaseResponse<List<ServicePaasMappingVO>> listServiceMap(String env) {
        List<ServicePaasMappingVO> list = relationSvrPaasService.listServiceMap(env);
        return ApiRequestSession.createResponse(o -> BaseResponse.build(list));
    }
}
