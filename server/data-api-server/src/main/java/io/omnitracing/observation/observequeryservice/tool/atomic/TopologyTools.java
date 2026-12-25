package io.omnitracing.observation.observequeryservice.tool.atomic;

import io.omnitracing.observation.observequeryservice.model.topology.TopologyNodeQueryRequest;
import io.omnitracing.observation.observequeryservice.service.TopologyService;
import io.omnitracing.observation.observequeryservice.tool.dto.topology.TopologyResult;
import io.omnitracing.observation.observequeryservice.tool.support.McpMarkdownFormatter;
import io.omnitracing.observation.observequeryservice.tool.support.QuerySafetyValidator;
import io.omnitracing.observation.observequeryservice.tool.support.ValidationResult;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 拓扑结构原子工具（L1 Topology Tools）
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TopologyTools {

    private final TopologyService topologyService;
    private final QuerySafetyValidator querySafetyValidator;

    @McpTool(name = "query_service_topology", description = "查询指定微服务的拓扑依赖关系（上游调用方、下游被依赖方），评估故障影响爆炸半径或定位异常流量入口")
    public String queryServiceTopology(
            @McpToolParam(description = "服务名称，必填，如 order-service", required = true) String serviceName,
            @McpToolParam(description = "命名空间/环境，必填，如 prod/test", required = true) String namespace,
            @McpToolParam(description = "依赖查询方向: UPSTREAM(仅查上游), DOWNSTREAM(仅查下游), BOTH(双向查询，默认)", required = false) String direction) {

        ValidationResult validation = querySafetyValidator.validateServiceAndNamespace(serviceName, namespace);
        if (!validation.isValid()) {
            return McpMarkdownFormatter.renderRejected(validation.getReason(), validation.getSuggestion());
        }

        String safeDirection = (direction == null || direction.trim().isEmpty()) ? "BOTH" : direction.trim().toUpperCase();

        TopologyNodeQueryRequest request = TopologyNodeQueryRequest.builder()
                .serviceName(serviceName.trim())
                .namespace(namespace.trim())
                .build();

        List<Object> upstream = new ArrayList<>();
        List<Object> downstream = new ArrayList<>();

        try {
            if ("UPSTREAM".equals(safeDirection) || "BOTH".equals(safeDirection)) {
                Object up = topologyService.queryApplicationUpstreamNodes(request);
                if (up instanceof List) {
                    upstream.addAll((List<?>) up);
                } else if (up != null) {
                    upstream.add(up);
                }
            }

            if ("DOWNSTREAM".equals(safeDirection) || "BOTH".equals(safeDirection)) {
                Object down = topologyService.queryApplicationDownstreamNodes(request);
                if (down instanceof List) {
                    downstream.addAll((List<?>) down);
                } else if (down != null) {
                    downstream.add(down);
                }
            }

            TopologyResult result = TopologyResult.builder()
                    .serviceName(serviceName)
                    .namespace(namespace)
                    .upstreamNodes(upstream)
                    .downstreamNodes(downstream)
                    .build();

            return McpMarkdownFormatter.renderTopologyResult(result);
        } catch (Exception e) {
            log.error("查询拓扑依赖异常: serviceName={}, namespace={}", serviceName, namespace, e);
            return McpMarkdownFormatter.renderError("拓扑服务数据查询异常: " + e.getMessage(), "请检查拓扑系统配置及连接");
        }
    }
}
