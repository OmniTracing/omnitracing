package io.omnitracing.observation.observequeryservice.controller;

import io.omnitracing.observation.observequeryservice.model.ApiResponse;
import io.omnitracing.observation.observequeryservice.model.topology.TopologyNodeQueryRequest;
import io.omnitracing.observation.observequeryservice.service.TopologyService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * @date 2026/8/10
 * @description 拓扑数据访问-控制器
 */
@Slf4j
@RestController
@RequestMapping("/api/topology")
public class TopologyController {

    @Autowired
    private TopologyService topologyService;


    @GetMapping("/application/query_downstream_nodes")
    public ApiResponse queryDownstreamNodes(
            @RequestParam String namespace,
            @RequestParam String serviceName) {
        TopologyNodeQueryRequest request = TopologyNodeQueryRequest.builder()
                .namespace(namespace)
                .serviceName(serviceName)
                .build();
        return ApiResponse.success(topologyService.queryApplicationDownstreamNodes(request));
    }

    @GetMapping("/application/query_upstream_nodes")
    public ApiResponse queryUpstreamNodes(
            @RequestParam String namespace,
            @RequestParam String serviceName) {
        TopologyNodeQueryRequest request = TopologyNodeQueryRequest.builder()
                .namespace(namespace)
                .serviceName(serviceName)
                .build();
        return ApiResponse.success(topologyService.queryApplicationUpstreamNodes(request));
    }
}
