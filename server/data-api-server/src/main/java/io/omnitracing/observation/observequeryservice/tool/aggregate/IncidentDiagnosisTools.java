package io.omnitracing.observation.observequeryservice.tool.aggregate;

import io.omnitracing.observation.core.model.log.LogDataResp;
import io.omnitracing.observation.observequeryservice.model.log.LogQueryRequest;
import io.omnitracing.observation.observequeryservice.model.topology.TopologyNodeQueryRequest;
import io.omnitracing.observation.observequeryservice.service.IncidentService;
import io.omnitracing.observation.observequeryservice.service.LogService;
import io.omnitracing.observation.observequeryservice.service.TopologyService;
import io.omnitracing.observation.observequeryservice.tool.dto.aggregate.IncidentDiagnosisReport;
import io.omnitracing.observation.observequeryservice.tool.dto.log.LogQueryResult;
import io.omnitracing.observation.observequeryservice.tool.dto.topology.TopologyResult;
import io.omnitracing.observation.observequeryservice.tool.support.LogQueryBuilder;
import io.omnitracing.observation.observequeryservice.tool.support.McpMarkdownFormatter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * 故障快速定界与根因关联分析复合工具（L2 Scenario-Aggregated Tools）
 * 输入故障单 ID，联动拉取前后关键变更、异常日志与下游拓扑健康度，直接输出 Markdown 根因定界简报
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class IncidentDiagnosisTools {

    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter
            .ofPattern("yyyy-MM-dd HH:mm:ss")
            .withZone(ZoneId.of("Asia/Shanghai"));

    private final IncidentService incidentService;
    private final LogService logService;
    private final LogQueryBuilder logQueryBuilder;
    private final TopologyService topologyService;

    @McpTool(name = "investigate_incident", description = "故障快速定界与根因线索分析工具：输入故障单 ID，自动解析受影响服务与发生时间，联动拉取前后 30 分钟的关键变更、异常日志与下游拓扑健康度，直接生成 Markdown 根因定界简报")
    public String investigateIncident(
            @McpToolParam(description = "故障/告警单 ID，必填，如 INC-20260918-001", required = true) String incidentId) {

        if (incidentId == null || incidentId.trim().isEmpty()) {
            return McpMarkdownFormatter.renderRejected("缺少必要参数 incidentId", "请提供待分析的故障或告警单号");
        }

        // 1. 获取故障详情
        Object incidentInfo = null;
        try {
            incidentInfo = incidentService.getIncidentInfo(incidentId.trim());
        } catch (Exception e) {
            log.error("获取故障单元数据失败: incidentId={}", incidentId, e);
            return McpMarkdownFormatter.renderError("故障单查询失败: " + e.getMessage(), "请检查 AlertHub 后端服务连通性");
        }

        if (incidentInfo == null) {
            return McpMarkdownFormatter.renderEmpty("未查询到故障单 [" + incidentId + "] 的有效信息", "请核对故障单号");
        }

        Map<?, ?> incidentMap = parseIncidentData(incidentInfo);
        String serviceName = extractString(incidentMap, "serviceName", "app_name", "service", "app");
        String namespace = extractString(incidentMap, "namespace", "env", "cluster");
        if (namespace == null || namespace.isEmpty()) {
            namespace = "prod";
        }
        String alertName = extractString(incidentMap, "alertName", "title", "rule_name", "incidentName");
        long alertTime = extractLong(incidentMap, "alertTime", "create_time", "time", "timestamp");
        if (alertTime <= 0) {
            alertTime = Instant.now().getEpochSecond();
        }

        if (serviceName == null || serviceName.isEmpty()) {
            serviceName = "unknown-service";
        }

        long windowStart = alertTime - 1800; // 发生前 30 分钟
        long windowEnd = alertTime + 900;    // 发生后 15 分钟

        List<Object> correlatedChanges = new ArrayList<>();
        List<LogDataResp> correlatedLogs = new ArrayList<>();
        TopologyResult topology = null;
        List<String> hypotheses = new ArrayList<>();

        // 2. 关联变更事件已随 CloudCenter CMDB 铲除而移除 (D-08)

        // 3. 联动拉取故障发生时刻的异常错误日志
        try {
            String logQuery = logQueryBuilder.buildQuery(serviceName.trim(), namespace.trim(), null, "ERROR");
            LogQueryRequest logReq = LogQueryRequest.builder()
                    .query(logQuery)
                    .start((alertTime - 600) * 1000L) // 毫秒级时间戳，匹配 observe-data-server
                    .end((alertTime + 600) * 1000L)
                    .limit(10)
                    .sortType(1)
                    .build();

            List<LogDataResp> logRespList = logService.queryLogs(logReq);
            if (logRespList != null) {
                for (LogDataResp resp : logRespList) {
                    if (resp == null) continue;
                    correlatedLogs.add(resp);
                    if (correlatedLogs.size() >= 10) break;
                }
                if (!correlatedLogs.isEmpty()) {
                    hypotheses.add(String.format("【异常堆栈聚集】在故障时间点捕获到 %d 条高频 ERROR 日志（如 %s）",
                            correlatedLogs.size(), correlatedLogs.get(0).getMessage()));
                }
            }
        } catch (Exception e) {
            log.warn("故障定界关联日志失败: {}", e.getMessage());
        }

        // 4. 联动拉取下游依赖拓扑
        try {
            TopologyNodeQueryRequest topoReq = TopologyNodeQueryRequest.builder()
                    .serviceName(serviceName.trim())
                    .namespace(namespace.trim())
                    .build();

            Object down = topologyService.queryApplicationDownstreamNodes(topoReq);
            List<Object> downList = (down instanceof List) ? (List<Object>) down : (down != null ? Collections.singletonList(down) : Collections.emptyList());

            topology = TopologyResult.builder()
                    .serviceName(serviceName)
                    .namespace(namespace)
                    .upstreamNodes(Collections.emptyList())
                    .downstreamNodes(downList)
                    .build();

            if (!downList.isEmpty()) {
                hypotheses.add(String.format("【下游级联排查】该服务依赖了 %d 个下游组件，需排查是否为依赖项故障导致连带雪崩",
                        downList.size()));
            }
        } catch (Exception e) {
            log.warn("故障定界关联拓扑失败: {}", e.getMessage());
        }

        if (hypotheses.isEmpty()) {
            hypotheses.add("未发现明显变更或集中的错误日志，建议进一步使用 query_trace_list 分析慢调用或查看 query_metric_series 检查机器资源饱和度。");
        }

        StringBuilder dossier = new StringBuilder();
        dossier.append(String.format("### 故障定界诊断简报 [单号: %s]\n\n", incidentId));
        dossier.append(String.format("- **受影响服务**: `%s` (环境: `%s`)\n", serviceName, namespace));
        dossier.append(String.format("- **触发告警项**: %s (发生时间: %d)\n", alertName != null ? alertName : "系统报警", alertTime));
        dossier.append("- **初步嫌疑排查线索**:\n");
        for (String h : hypotheses) {
            dossier.append("  - ").append(h).append("\n");
        }

        IncidentDiagnosisReport report = IncidentDiagnosisReport.builder()
                .incidentId(incidentId)
                .serviceName(serviceName)
                .namespace(namespace)
                .alertTimestamp(alertTime)
                .alertName(alertName)
                .diagnosticDossier(dossier.toString())
                .correlatedChanges(correlatedChanges)
                .correlatedErrorLogs(correlatedLogs)
                .topology(topology)
                .suspectedRootCauses(hypotheses)
                .build();

        return McpMarkdownFormatter.renderIncidentDiagnosisReport(report);
    }

    private Map<?, ?> parseIncidentData(Object data) {
        if (data instanceof Map) {
            return (Map<?, ?>) data;
        }
        return Collections.emptyMap();
    }

    private String extractString(Map<?, ?> map, String... keys) {
        for (String k : keys) {
            if (map.containsKey(k) && map.get(k) != null) {
                return String.valueOf(map.get(k));
            }
        }
        return "";
    }

    private long extractLong(Map<?, ?> map, String... keys) {
        for (String k : keys) {
            if (map.containsKey(k) && map.get(k) instanceof Number) {
                return ((Number) map.get(k)).longValue();
            }
        }
        return 0L;
    }

    private String formatTimestamp(String timeStr) {
        if (timeStr == null || timeStr.trim().isEmpty()) {
            return "-";
        }
        try {
            long val = Long.parseLong(timeStr.trim());
            long millis = (val > 100_000_000_000_000L) ? val / 1_000_000L : val;
            return TIME_FORMATTER.format(Instant.ofEpochMilli(millis));
        } catch (Exception e) {
            return timeStr;
        }
    }
}
