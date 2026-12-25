package io.omnitracing.observation.observequeryservice.service;

import io.omnitracing.observation.observequeryservice.client.TopologyClient;
import io.omnitracing.observation.observequeryservice.model.topology.TopologyNodeQueryRequest;
import io.omnitracing.observation.observequeryservice.model.topology.VertexDataResult;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * @date 2026/8/10
 * @description 拓扑服务-service
 */
@Service
public class TopologyService {

    @Autowired
    private TopologyClient topologyClient;

    /**
     * 查询拓扑数据-下游节点-应用粒度
     *
     * @param request 查询请求VO
     * @return
     */
    public Object queryApplicationDownstreamNodes(TopologyNodeQueryRequest request) {
        return topologyClient.queryApplicationDownstreamNodes(request.getServiceName(), request.getNamespace());
    }

    /**
     * 查询拓扑数据-上游节点-应用粒度
     *
     * @param request 查询请求VO
     * @return
     */
    public Object queryApplicationUpstreamNodes(TopologyNodeQueryRequest request) {
        return topologyClient.queryApplicationUpstreamNodes(request.getServiceName(), request.getNamespace());
    }
}
