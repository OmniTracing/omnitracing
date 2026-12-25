package io.omnitracing.observation.observequeryservice.tool.atomic;

import io.omnitracing.observation.observequeryservice.service.IncidentService;
import io.omnitracing.observation.observequeryservice.tool.support.McpMarkdownFormatter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

/**
 * 故障与告警原子工具（L1 Incident Tools）
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class IncidentTools {

    private final IncidentService incidentService;

    @McpTool(name = "get_incident_detail", description = "根据故障单或告警单 ID 获取故障元数据详情（包含告警规则名、告警触发时间、受影响服务与指标阈值）")
    public String getIncidentDetail(
            @McpToolParam(description = "故障/告警单 ID，必填，如 INC-20260918-001", required = true) String incidentId) {

        if (incidentId == null || incidentId.trim().isEmpty()) {
            return McpMarkdownFormatter.renderRejected("缺少必要参数 incidentId", "请提供待分析的故障或告警单号");
        }

        try {
            Object incidentInfo = incidentService.getIncidentInfo(incidentId.trim());
            if (incidentInfo == null) {
                return McpMarkdownFormatter.renderEmpty("未查询到 incidentId=" + incidentId + " 的故障信息", "请核对故障单号是否有效");
            }
            return McpMarkdownFormatter.renderIncidentDetail(incidentId, incidentInfo);
        } catch (Exception e) {
            log.error("查询故障详情异常: incidentId={}", incidentId, e);
            return McpMarkdownFormatter.renderError("故障单查询服务异常: " + e.getMessage(), "请检查 AlertHub 后端服务连通性");
        }
    }
}
