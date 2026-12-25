package io.omnitracing.observation.observequeryservice.tool.dto.topology;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 结构化拓扑分析结果
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TopologyResult {

    private String serviceName;
    private String namespace;
    private List<Object> upstreamNodes;
    private List<Object> downstreamNodes;
}
