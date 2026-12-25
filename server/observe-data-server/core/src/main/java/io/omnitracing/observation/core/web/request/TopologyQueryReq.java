package io.omnitracing.observation.core.web.request;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

/**
 * @date 2026/8/10
 * @description 拓扑上下游节点查询请求
 */
@Data
public class TopologyQueryReq {

    /**
     * 命名空间
     */
    private String namespace;

    /**
     * 服务名称
     */
    private String serviceName;
}
