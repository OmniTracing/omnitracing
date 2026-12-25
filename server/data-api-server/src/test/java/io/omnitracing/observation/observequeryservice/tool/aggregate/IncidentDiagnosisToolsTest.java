package io.omnitracing.observation.observequeryservice.tool.aggregate;

import io.omnitracing.observation.core.model.log.LogDataResp;
import io.omnitracing.observation.observequeryservice.service.IncidentService;
import io.omnitracing.observation.observequeryservice.service.LogService;
import io.omnitracing.observation.observequeryservice.service.TopologyService;
import io.omnitracing.observation.observequeryservice.tool.support.LogQueryBuilder;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class IncidentDiagnosisToolsTest {

    @Mock
    private IncidentService incidentService;

    @Mock
    private LogService logService;

    @Spy
    private LogQueryBuilder logQueryBuilder = new LogQueryBuilder();

    @Mock
    private TopologyService topologyService;

    @InjectMocks
    private IncidentDiagnosisTools incidentDiagnosisTools;

    @Test
    @DisplayName("故障单号为空时拦截请求并返回 Markdown")
    void investigateIncident_rejectEmptyId() {
        String md = incidentDiagnosisTools.investigateIncident("");
        assertNotNull(md);
        assertTrue(md.contains("[REJECTED]"));
        assertTrue(md.contains("incidentId"));
    }

    @Test
    @DisplayName("根据故障单号一键关联变更与异常并生成 Markdown 诊断简报")
    void investigateIncident_success() {
        Map<String, Object> incInfo = Map.of(
                "serviceName", "order-svc",
                "namespace", "prod",
                "alertName", "CPU使用率超限报警",
                "alertTime", 1700000000L
        );
        when(incidentService.getIncidentInfo("INC-001")).thenReturn(incInfo);

        LogDataResp logResp = LogDataResp.builder()
                .log(Map.of(
                        "_time", "1700000000000",
                        "_msg", "OOM error in container",
                        "severity", "ERROR"
                ))
                .build();
        when(logService.queryLogs(any())).thenReturn(Collections.singletonList(logResp));

        when(topologyService.queryApplicationDownstreamNodes(any())).thenReturn(Collections.singletonList("db-mysql"));

        String md = incidentDiagnosisTools.investigateIncident("INC-001");

        assertNotNull(md);
        assertTrue(md.contains("故障根因快速定界简报 [单号: `INC-001`]"));
        assertTrue(md.contains("受影响服务"));
        assertTrue(md.contains("`order-svc`"));
        assertTrue(md.contains("异常堆栈聚集"));
        assertTrue(md.contains("下游级联排查"));
        assertTrue(md.contains("建议智能体后续行动步骤"));
        assertFalse(md.contains("高嫌疑度变更"));
        assertTrue(md.contains("db-mysql"));
        assertTrue(md.contains("OOM error"));
    }
}
