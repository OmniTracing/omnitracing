package io.omnitracing.observation.observequeryservice.tool.dto.aggregate;

import io.omnitracing.observation.core.model.log.LogDataResp;
import io.omnitracing.observation.observequeryservice.tool.dto.metric.MetricSeriesSummary;
import io.omnitracing.observation.observequeryservice.tool.dto.topology.TopologyResult;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

/**
 * 服务全景体检结果
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ServiceOverviewResult {

    private String serviceName;
    private String namespace;
    private String duration;
    private String healthStatus; // HEALTHY, WARNING, CRITICAL
    private String healthSummary;

    /**
     * 黄金指标表现
     */
    private Map<String, MetricSeriesSummary> goldenMetrics;

    /**
     * 最新高危异常日志
     */
    private List<LogDataResp> recentErrorLogs;

    /**
     * 近期变更事件列表
     */
    private List<?> recentChangeEvents;

    /**
     * 上下游依赖拓扑
     */
    private TopologyResult topology;
}
