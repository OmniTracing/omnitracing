package io.omnitracing.observation.core.web.controller;

import io.omnitracing.observation.core.common.base.BaseExceptionCode;
import io.omnitracing.observation.core.common.base.BusinessException;
import io.omnitracing.observation.core.common.base.BaseResponse;
import io.omnitracing.observation.core.service.TopologyService;
import io.omnitracing.observation.core.web.request.TopologyQueryReq;
import io.omnitracing.observation.core.web.response.VertexDataResp;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * @date 2026/8/10
 * @description 拓扑数据查询
 */
@RestController
@RequestMapping("/v1/api_server/topology")
public class TopologyController {

    @Autowired
    private TopologyService topologyService;

    /**
     * 查询指定节点的下游节点
     */
    @GetMapping("/application/query_downstream_nodes")
    public BaseResponse<List<VertexDataResp>> queryDownstreamNodes(TopologyQueryReq req) {
        checkParam(req);
        return topologyService.queryDownstreamNodes(req.getServiceName(), req.getNamespace());
    }

    /**
     * 查询指定节点的上游节点
     */
    @GetMapping("/application/query_upstream_nodes")
    public BaseResponse<List<VertexDataResp>> queryUpstreamNodes(TopologyQueryReq req) {
        checkParam(req);
        return topologyService.queryUpstreamNodes(req.getServiceName(), req.getNamespace());
    }

    /**
     * 校验参数
     *
     * @param req
     */
    private void checkParam(TopologyQueryReq req) {
        if (req == null) {
            throw new BusinessException(BaseExceptionCode.PARAM_ERROR.getCode(), "请求参数不能为空");
        }
        if (!StringUtils.hasText(req.getServiceName())) {
            throw new BusinessException(BaseExceptionCode.PARAM_ERROR.getCode(), "service_name 不能为空");
        }
        if (!StringUtils.hasText(req.getNamespace())) {
            throw new BusinessException(BaseExceptionCode.PARAM_ERROR.getCode(), "namespace 不能为空");
        }
    }
}
