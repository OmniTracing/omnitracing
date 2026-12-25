package io.omnitracing.alerthub.web.controller;

import io.omnitracing.alerthub.model.BaseResponse;
import io.omnitracing.alerthub.service.RelationSvrPaasService;
import io.omnitracing.alerthub.web.ApiRequestSession;
import io.omnitracing.alerthub.web.controller.resp.ServiceMappingVO;
import io.omnitracing.alerthub.client.datacollector.dto.SvrTopologyDTO;
import org.apache.commons.collections4.CollectionUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 服务相关
 *
 * @create 2025/3/5 19:07
 */
@RestController
@RequestMapping("/service")
public class ServiceMappingController {

    @Autowired
    private RelationSvrPaasService relationSvrPaasService;

    /**
     * 查询当前业务组的所有实例
     *
     * @param env
     * @return
     */
    @RequestMapping("/list")
    public BaseResponse<List<ServiceMappingVO>> listService(@RequestParam("env") String env) {
        List<SvrTopologyDTO> topologyList = relationSvrPaasService.listAllServiceTopology(env);
        if (CollectionUtils.isEmpty(topologyList)) {
            return ApiRequestSession.createResponse(o -> BaseResponse.build(null));
        }
        List<ServiceMappingVO> serviceList = new ArrayList<>();
        for (SvrTopologyDTO svrTopologyDTO : topologyList) {
            serviceList.add(new ServiceMappingVO(null, svrTopologyDTO.getServiceName()));
        }
        // 排序、去重
        List<ServiceMappingVO> rtList = serviceList.stream().distinct().sorted(Comparator.comparing(ServiceMappingVO::getService)).collect(Collectors.toList());
        return ApiRequestSession.createResponse(o -> BaseResponse.build(rtList));
    }


}
