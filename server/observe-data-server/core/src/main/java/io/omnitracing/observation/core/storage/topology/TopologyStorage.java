package io.omnitracing.observation.core.storage.topology;

import io.omnitracing.observation.core.model.topology.VertexDataModel;

import java.util.List;

/**
 * @date 2026/8/7
 * @description 拓扑信息查询
 */
public interface TopologyStorage {

    /**
     * 查询节点下游的点模型
     *
     * @param serviceName 服务名
     * @param namespace 命名空间
     * @return
     */
    List<VertexDataModel> queryDownstreamNodes(String serviceName, String namespace);


    /**
     * 查询节点上游的点模型
     *
     * @param serviceName 服务名
     * @param namespace 命名空间
     * @return
     */
    List<VertexDataModel> queryUpstreamNodes(String serviceName, String namespace);


}
