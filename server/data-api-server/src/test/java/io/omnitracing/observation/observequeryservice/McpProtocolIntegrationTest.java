package io.omnitracing.observation.observequeryservice;

import io.omnitracing.observation.observequeryservice.tool.aggregate.IncidentDiagnosisTools;
import io.omnitracing.observation.observequeryservice.tool.aggregate.ServiceOverviewTools;
import io.omnitracing.observation.observequeryservice.tool.atomic.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;

import static org.junit.jupiter.api.Assertions.*;

/**
 * MCP 端到端集成与组件装配测试（Seam 1 & 组件注册切面）
 */
@SpringBootTest
class McpProtocolIntegrationTest {

    @Autowired
    private ApplicationContext applicationContext;

    @Autowired
    private MetricTools metricTools;

    @Autowired
    private TraceTools traceTools;

    @Autowired
    private LogTools logTools;

    @Autowired
    private TopologyTools topologyTools;

    @Autowired
    private IncidentTools incidentTools;

    @Autowired
    private ServiceOverviewTools serviceOverviewTools;

    @Autowired
    private IncidentDiagnosisTools incidentDiagnosisTools;

    @Test
    @DisplayName("验证所有 L1 原子工具与 L2 场景聚合工具已成功由 Spring 容器装配")
    void allMcpToolsBeansLoaded() {
        assertNotNull(metricTools, "MetricTools 必须已注册为 Spring Bean");
        assertNotNull(traceTools, "TraceTools 必须已注册为 Spring Bean");
        assertNotNull(logTools, "LogTools 必须已注册为 Spring Bean");
        assertNotNull(topologyTools, "TopologyTools 必须已注册为 Spring Bean");
        assertFalse(applicationContext.containsBean("eventTools"), "EventTools (CMDB/CloudCenter) 必须已移除");
        assertNotNull(incidentTools, "IncidentTools 必须已注册为 Spring Bean");
        assertNotNull(serviceOverviewTools, "ServiceOverviewTools 必须已注册为 Spring Bean");
        assertNotNull(incidentDiagnosisTools, "IncidentDiagnosisTools 必须已注册为 Spring Bean");
    }

    @Test
    @DisplayName("端到端调用: 验证 ServiceOverviewTools 安全拦截与正确 Markdown 结构")
    void endToEnd_serviceOverviewToolGuardrail() {
        // 缺少 serviceName 应被拦截
        String rejectedMd = serviceOverviewTools.inspectServiceOverview("", "prod", "1h");
        assertNotNull(rejectedMd);
        assertTrue(rejectedMd.contains("[REJECTED]"));
        assertTrue(rejectedMd.contains("serviceName"));
        assertTrue(rejectedMd.contains("💡 **修正建议**"));
    }

    @Test
    @DisplayName("端到端调用: 验证 LogTools 针对无界跨度的强拦截 Markdown 输出")
    void endToEnd_logToolGuardrail() {
        // 跨度超限应被拦截
        String rejectedMd = logTools.queryLogs("demo-svc", "prod", "error", "ERROR", "5h", null, null, 20);
        assertNotNull(rejectedMd);
        assertTrue(rejectedMd.contains("[REJECTED]"));
        assertTrue(rejectedMd.contains("2 小时"));
        assertTrue(rejectedMd.contains("💡 **修正建议**"));
    }

    @Test
    @DisplayName("端到端调用: 验证 MetricTools 常用可用指标探测 Markdown 输出")
    void endToEnd_metricListAvailable() {
        String md = metricTools.listAvailableMetrics();
        assertNotNull(md);
        assertTrue(md.contains("系统可用指标语义库"));
        assertTrue(md.contains("query_metric_series"));
    }
}
