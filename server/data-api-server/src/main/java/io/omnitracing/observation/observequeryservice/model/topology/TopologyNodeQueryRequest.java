package io.omnitracing.observation.observequeryservice.model.topology;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * @date 2026/8/10
 * @description 拓扑节点查询请求-VO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TopologyNodeQueryRequest {

    /**
     * 命名空间
     */
    private String namespace;

    /**
     * 服务名
     */
    private String serviceName;

}
