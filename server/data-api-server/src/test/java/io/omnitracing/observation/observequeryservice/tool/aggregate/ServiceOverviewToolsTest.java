package io.omnitracing.observation.observequeryservice.tool.aggregate;

import io.omnitracing.observation.observequeryservice.model.metric.MetricSeries;
import io.omnitracing.observation.observequeryservice.model.metric.MetricSeriesData;
import io.omnitracing.observation.observequeryservice.service.LogService;
import io.omnitracing.observation.observequeryservice.service.MetricService;
import io.omnitracing.observation.observequeryservice.service.TopologyService;
import io.omnitracing.observation.observequeryservice.tool.support.LogQueryBuilder;
import io.omnitracing.observation.observequeryservice.tool.support.MetricAliasResolver;
import io.omnitracing.observation.observequeryservice.tool.support.QuerySafetyValidator;
import io.omnitracing.observation.observequeryservice.tool.support.TimeRangeParser;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ServiceOverviewToolsTest {

    @Mock
    private MetricService metricService;

    @Mock
    private MetricAliasResolver metricAliasResolver;

    @Mock
    private LogService logService;

    @Spy
    private LogQueryBuilder logQueryBuilder = new LogQueryBuilder();

    @Mock
    private TopologyService topologyService;

    @Spy
    private TimeRangeParser timeRangeParser = new TimeRangeParser();

    @Spy
    private QuerySafetyValidator querySafetyValidator = new QuerySafetyValidator();

    @InjectMocks
    private ServiceOverviewTools serviceOverviewTools;

    @Test
    @DisplayName("服务名为空时拦截请求并返回 Markdown")
    void inspectServiceOverview_rejectEmptyService() {
        String md = serviceOverviewTools.inspectServiceOverview("", "prod", "1h");
        assertNotNull(md);
        assertTrue(md.contains("[REJECTED]"));
        assertTrue(md.contains("serviceName"));
    }

    @Test
    @DisplayName("一键聚合指标、异常日志、变更与拓扑成功生成健康体检 Markdown 报告")
    void inspectServiceOverview_success() {
        MetricAliasResolver.ResolvedMetric resolved = MetricAliasResolver.ResolvedMetric.builder()
                .metricGroupId(1L)
                .metricId(10L)
                .metricKey("cpu_usage")
                .metricAlias("cpu")
                .unit("%")
                .build();
        when(metricAliasResolver.resolve("cpu", "")).thenReturn(Optional.of(resolved));

        MetricSeries series = MetricSeries.builder()
                .seriesName("app=order-svc")
                .timeStamp(List.of(1700000000L))
                .values(List.of(20.0))
                .build();
        when(metricService.queryMetricSeries(any())).thenReturn(MetricSeriesData.builder()
                .metricSeries(Collections.singletonList(series))
                .build());

        when(logService.queryLogs(any())).thenReturn(Collections.emptyList());
        when(topologyService.queryApplicationUpstreamNodes(any())).thenReturn(Collections.singletonList("gateway"));
        when(topologyService.queryApplicationDownstreamNodes(any())).thenReturn(Collections.singletonList("db"));

        String md = serviceOverviewTools.inspectServiceOverview("order-svc", "prod", "1h");

        assertNotNull(md);
        assertTrue(md.contains("服务全景综合体检报告: `order-svc` (环境: `prod`)"));
        assertTrue(md.contains("健康度定界评级"));
        assertTrue(md.contains("黄金指标表现矩阵"));
        assertTrue(md.contains("上游调用方"));
        assertTrue(md.contains("下游"));
        assertTrue(md.contains("gateway"));
        assertTrue(md.contains("db"));
        assertTrue(md.contains("HEALTHY"));
    }
}
