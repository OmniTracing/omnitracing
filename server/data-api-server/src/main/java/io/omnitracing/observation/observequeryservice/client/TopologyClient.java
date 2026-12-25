package io.omnitracing.observation.observequeryservice.client;

import io.omnitracing.observation.observequeryservice.model.topology.VertexDataResult;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * @date 2026/8/10
 * @description 拓扑数据客户端
 */
@Component
public class TopologyClient {

    private final RestTemplate restTemplate;

    public TopologyClient(@Qualifier("observeRestTemplate") RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    /**
     * 查询拓扑数据-下游节点-应用粒度
     *
     * @param serviceName 服务名
     * @param namespace 命名空间
     * @return
     */
    public Object queryApplicationDownstreamNodes(String serviceName, String namespace) {
        String url = UriComponentsBuilder.fromPath("/v1/api_server/topology/application/query_downstream_nodes")
                .queryParam("serviceName", serviceName)
                .queryParam("namespace", namespace)
                .toUriString();
        return restTemplate.getForObject(url, Object.class);
    }

    /**
     * 查询拓扑数据-上游节点-应用粒度
     *
     * @param serviceName 服务名
     * @param namespace 命名空间
     * @return
     */
    public Object queryApplicationUpstreamNodes(String serviceName, String namespace) {
        String url = UriComponentsBuilder.fromPath("/v1/api_server/topology/application/query_upstream_nodes")
                .queryParam("serviceName", serviceName)
                .queryParam("namespace", namespace)
                .toUriString();
        return restTemplate.getForObject(url, Object.class);
    }

}
