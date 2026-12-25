package io.omnitracing.observation.core.service;

import io.omnitracing.observation.core.common.base.BaseResponse;
import io.omnitracing.observation.core.web.response.VertexDataResp;

import java.util.List;

/**
 * @date 2026/8/10
 * @description 拓扑数据查询
 */
public interface TopologyService {

    /**
     * 查询节点下游的点模型
     *
     * @param serviceName 服务名
     * @param namespace   命名空间
     * @return
     */
    BaseResponse<List<VertexDataResp>> queryDownstreamNodes(String serviceName, String namespace);

    /**
     * 查询节点上游的点模型
     *
     * @param serviceName 服务名
     * @param namespace   命名空间
     * @return
     */
    BaseResponse<List<VertexDataResp>> queryUpstreamNodes(String serviceName, String namespace);
}
