package io.omnitracing.observation.observequeryservice.tool.atomic;

import io.omnitracing.observation.observequeryservice.model.metric.*;
import io.omnitracing.observation.observequeryservice.service.MetricService;
import io.omnitracing.observation.observequeryservice.tool.dto.metric.CategorizedMetricsResult;
import io.omnitracing.observation.observequeryservice.tool.dto.metric.MetricSeriesSummary;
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

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MetricToolsTest {

    @Mock
    private MetricService metricService;

    @Mock
    private MetricAliasResolver metricAliasResolver;

    @Spy
    private TimeRangeParser timeRangeParser = new TimeRangeParser();

    @Spy
    private QuerySafetyValidator querySafetyValidator = new QuerySafetyValidator();

    @InjectMocks
    private MetricTools metricTools;

    @Test
    @DisplayName("当时间跨度超过 24 小时上限时，指标查询安全护栏直接拦截并返回 Markdown")
    void queryMetricSeries_rejectOversizedDuration() {
        String md = metricTools.queryMetricSeries("demo-svc", "prod", "apm_app", "cpu", "48h", null, null, 60);

        assertNotNull(md);
        assertTrue(md.contains("[REJECTED]"));
        assertTrue(md.contains("24 小时"));
        verifyNoInteractions(metricService);
    }

    @Test
    @DisplayName("指定指标组英文名未能匹配指标时，返回该指标组支持的可用指标引导")
    void queryMetricSeries_unknownMetricInGroup() {
        when(metricAliasResolver.resolve(eq("apm_app"), eq("non_exist"), eq("demo-svc"))).thenReturn(Optional.empty());
        when(metricAliasResolver.listAvailableAliasesInGroup(eq("apm_app"), eq("demo-svc"))).thenReturn(List.of("container_cpu_usage_percent", "http_requests_total"));

        String md = metricTools.queryMetricSeries("demo-svc", "prod", "apm_app", "non_exist", "1h", null, null, 60);

        assertNotNull(md);
        assertTrue(md.contains("[EMPTY]"));
        assertTrue(md.contains("未能在指标组 'apm_app' 中识别指标名称 'non_exist'"));
        assertTrue(md.contains("container_cpu_usage_percent"));
        verifyNoInteractions(metricService);
    }

    @Test
    @DisplayName("合法参数成功解析指标并完成统计指标计算与时序返回 Markdown（包含指标组英文名）")
    void queryMetricSeries_success() {
        MetricAliasResolver.ResolvedMetric resolved = MetricAliasResolver.ResolvedMetric.builder()
                .metricGroupId(1L)
                .metricId(10L)
                .metricGroupKey("apm_app")
                .metricKey("cpu_usage")
                .metricAlias("CPU使用率")
                .unit("%")
                .build();

        when(metricAliasResolver.resolve(eq("apm_app"), eq("cpu"), eq("demo-svc"))).thenReturn(Optional.of(resolved));

        MetricSeries series = MetricSeries.builder()
                .seriesName("app=demo-svc")
                .timeStamp(List.of(1700000000L, 1700000060L))
                .values(List.of(15.5, 25.5))
                .build();

        MetricSeriesData data = MetricSeriesData.builder()
                .metricGroupId(1L)
                .metricId(10L)
                .metricAlias("CPU使用率")
                .step(60)
                .metricSeries(Collections.singletonList(series))
                .build();

        when(metricService.queryMetricSeries(any())).thenReturn(data);

        String md = metricTools.queryMetricSeries("demo-svc", "prod", "apm_app", "cpu", "1h", null, null, 60);

        assertNotNull(md);
        assertTrue(md.contains("[SUCCESS]"));
        assertTrue(md.contains("CPU使用率"));
        assertTrue(md.contains("均值=`20.50%`"));
        assertTrue(md.contains("峰值=`25.50%`"));
        assertTrue(md.contains("谷值=`15.50%`"));
        verify(metricService, times(1)).queryMetricSeries(any());
    }

    @Test
    @DisplayName("未传 serviceName 探查系统可用指标语义库返回按分类归集的系统指标 Markdown")
    void listAvailableMetrics_systemOnly() {
        Metric m = new Metric();
        m.setId(101L);
        m.setMetricKey("container_cpu_usage_percent");
        m.setMetricAlias("CPU利用率");
        m.setUnit("%");

        MetricGroup g = new MetricGroup();
        g.setMetricGroupId(10L);
        g.setMetricGroupKey("apm_app");
        g.setMetricGroupAlias("应用性能指标组");
        g.setMetrics(List.of(m));

        Map<MetricGroupCategory, List<MetricGroup>> categorized = new LinkedHashMap<>();
        categorized.put(MetricGroupCategory.APM, List.of(g));

        CategorizedMetricsResult result = CategorizedMetricsResult.builder()
                .serviceName(null)
                .categorizedGroups(categorized)
                .totalSystemMetrics(1)
                .totalCustomMetrics(0)
                .build();

        when(metricAliasResolver.getCategorizedMetrics(null)).thenReturn(result);

        String md = metricTools.listAvailableMetrics();

        assertNotNull(md);
        assertTrue(md.contains("系统可用指标语义库 (共 1 项系统指标已建模)"));
        assertTrue(md.contains("🚀 应用性能指标 (APM, 共 1 项)"));
        assertTrue(md.contains("`apm_app`"));
        assertTrue(md.contains("`container_cpu_usage_percent`"));
        assertTrue(md.contains("传入 `service_name` 参数可组合查询该微服务特有的业务自定义指标组"));
    }

    @Test
    @DisplayName("传入 serviceName 时返回系统指标 + 业务自定义指标组合定义")
    void listAvailableMetrics_withServiceName() {
        Metric mSys = new Metric();
        mSys.setId(101L);
        mSys.setMetricKey("container_cpu_usage_percent");
        mSys.setMetricAlias("CPU利用率");
        mSys.setUnit("%");

        MetricGroup gSys = new MetricGroup();
        gSys.setMetricGroupId(10L);
        gSys.setMetricGroupKey("apm_app");
        gSys.setMetricGroupAlias("应用性能指标组");
        gSys.setMetrics(List.of(mSys));

        Metric mCustom = new Metric();
        mCustom.setId(201L);
        mCustom.setMetricKey("order_payment_count");
        mCustom.setMetricAlias("支付成功数");
        mCustom.setUnit("笔");

        MetricGroup gCustom = new MetricGroup();
        gCustom.setMetricGroupId(20L);
        gCustom.setMetricGroupKey("biz_order");
        gCustom.setMetricGroupAlias("订单业务指标");
        gCustom.setMetrics(List.of(mCustom));

        Map<MetricGroupCategory, List<MetricGroup>> categorized = new LinkedHashMap<>();
        categorized.put(MetricGroupCategory.APM, List.of(gSys));
        categorized.put(MetricGroupCategory.CUSTOM, List.of(gCustom));

        CategorizedMetricsResult result = CategorizedMetricsResult.builder()
                .serviceName("order-service")
                .categorizedGroups(categorized)
                .totalSystemMetrics(1)
                .totalCustomMetrics(1)
                .build();

        when(metricAliasResolver.getCategorizedMetrics("order-service")).thenReturn(result);

        String md = metricTools.listAvailableMetrics("order-service");

        assertNotNull(md);
        assertTrue(md.contains("系统与服务可用指标语义库 (系统指标 1 项, 服务 'order-service' 自定义指标 1 项)"));
        assertTrue(md.contains("🚀 应用性能指标 (APM, 共 1 项)"));
        assertTrue(md.contains("🎯 应用自定义指标 (CUSTOM, 共 1 项)"));
        assertTrue(md.contains("`biz_order`"));
        assertTrue(md.contains("`order_payment_count`"));
        assertTrue(md.contains("query_metric_series"));
    }

    @Test
    @DisplayName("传入 serviceName 但无自定义指标时，提示未登记")
    void listAvailableMetrics_withServiceName_emptyCustom() {
        Map<MetricGroupCategory, List<MetricGroup>> categorized = new LinkedHashMap<>();
        categorized.put(MetricGroupCategory.APM, Collections.emptyList());

        CategorizedMetricsResult result = CategorizedMetricsResult.builder()
                .serviceName("order-service")
                .categorizedGroups(categorized)
                .totalSystemMetrics(0)
                .totalCustomMetrics(0)
                .build();

        when(metricAliasResolver.getCategorizedMetrics("order-service")).thenReturn(result);

        String md = metricTools.listAvailableMetrics("order-service");

        assertNotNull(md);
        assertTrue(md.contains("微服务 `order-service` 暂未登记业务自定义指标"));
        assertFalse(md.contains("指引去配置"));
    }
}
