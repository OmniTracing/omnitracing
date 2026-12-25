package io.omnitracing.observation.observequeryservice.tool.support;

import io.omnitracing.observation.observequeryservice.model.metric.*;
import io.omnitracing.observation.observequeryservice.service.MetricService;
import io.omnitracing.observation.observequeryservice.tool.dto.metric.CategorizedMetricsResult;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MetricAliasResolverTest {

    @Mock
    private MetricService metricService;

    @InjectMocks
    private MetricAliasResolver resolver;

    @Test
    @DisplayName("通过指标组英文名与指标名唯一定位解析，消除不同指标组同名指标的冲突")
    void resolveMetricWithGroupKey_uniquenessConstraint() {
        // 模拟 group1: apm_app 中包含 cpu_usage (metricId=101)
        Metric m1 = new Metric();
        m1.setId(101L);
        m1.setMetricKey("cpu_usage");
        m1.setMetricAlias("应用CPU");

        MetricGroup g1 = new MetricGroup();
        g1.setMetricGroupId(10L);
        g1.setMetricGroupKey("apm_app");
        g1.setMetrics(List.of(m1));

        // 模拟 group2: system_container 中也包含同名 cpu_usage (metricId=201)
        Metric m2 = new Metric();
        m2.setId(201L);
        m2.setMetricKey("cpu_usage");
        m2.setMetricAlias("容器CPU");

        MetricGroup g2 = new MetricGroup();
        g2.setMetricGroupId(20L);
        g2.setMetricGroupKey("system_container");
        g2.setMetrics(List.of(m2));

        MetricGroupData data = new MetricGroupData();
        data.setList(List.of(g1, g2));
        MetricGroupResult groupResult = new MetricGroupResult();
        groupResult.setDat(data);

        when(metricService.listAllMetricGroups(eq(""), eq("SYSTEM"))).thenReturn(groupResult);

        // 1. 指定 apm_app 时唯一定位至 metricId=101
        Optional<MetricAliasResolver.ResolvedMetric> res1 = resolver.resolve("apm_app", "cpu_usage", "");
        assertTrue(res1.isPresent());
        assertEquals(10L, res1.get().getMetricGroupId());
        assertEquals(101L, res1.get().getMetricId());
        assertEquals("apm_app", res1.get().getMetricGroupKey());

        // 2. 指定 system_container 时唯一定位至 metricId=201
        Optional<MetricAliasResolver.ResolvedMetric> res2 = resolver.resolve("system_container", "cpu_usage", "");
        assertTrue(res2.isPresent());
        assertEquals(20L, res2.get().getMetricGroupId());
        assertEquals(201L, res2.get().getMetricId());
        assertEquals("system_container", res2.get().getMetricGroupKey());

        // 3. 支持斜杠组合写法 apm_app/cpu_usage
        Optional<MetricAliasResolver.ResolvedMetric> res3 = resolver.resolve("apm_app/cpu_usage", "");
        assertTrue(res3.isPresent());
        assertEquals(101L, res3.get().getMetricId());

        // 4. 查询特定组下可用指标列表
        List<String> inGroup = resolver.listAvailableAliasesInGroup("apm_app", "");
        assertEquals(List.of("cpu_usage"), inGroup);
    }

    @Test
    @DisplayName("通过自然语言别名（如 cpu/CPU利用率）自动解析为对应的 metricGroupId 与 metricId")
    void resolveMetricByAlias() {
        // 模拟元数据层返回的系统指标组与指标
        Metric m = new Metric();
        m.setId(101L);
        m.setMetricKey("container_cpu_usage_percent");
        m.setMetricAlias("CPU利用率");
        m.setUnit("%");

        MetricGroup g = new MetricGroup();
        g.setMetricGroupId(10L);
        g.setMetricGroupKey("system_container");
        g.setMetricGroupAlias("容器基础资源");
        g.setMetricGroupCategory("HOST");
        g.setMetrics(Collections.singletonList(m));

        MetricGroupData data = new MetricGroupData();
        data.setList(Collections.singletonList(g));
        MetricGroupResult groupResult = new MetricGroupResult();
        groupResult.setDat(data);

        when(metricService.listAllMetricGroups(eq(""), eq("SYSTEM"))).thenReturn(groupResult);

        Optional<MetricAliasResolver.ResolvedMetric> resolved = resolver.resolve("cpu", "");

        assertTrue(resolved.isPresent());
        assertEquals(10L, resolved.get().getMetricGroupId());
        assertEquals(101L, resolved.get().getMetricId());
        assertEquals("CPU利用率", resolved.get().getMetricAlias());
        assertEquals("%", resolved.get().getUnit());
    }

    @Test
    @DisplayName("当传入微服务 targetId 时，优先解析该服务特有的业务自定义指标")
    void resolveCustomMetric_whenTargetIdProvided() {
        // 模拟系统指标
        Metric sysM = new Metric();
        sysM.setId(101L);
        sysM.setMetricKey("qps");
        sysM.setMetricAlias("系统QPS");

        MetricGroup sysG = new MetricGroup();
        sysG.setMetricGroupId(10L);
        sysG.setMetricGroupCategory("APM");
        sysG.setMetrics(List.of(sysM));

        MetricGroupData sysData = new MetricGroupData();
        sysData.setList(List.of(sysG));
        MetricGroupResult sysResult = new MetricGroupResult();
        sysResult.setDat(sysData);

        // 模拟订单服务的业务自定义指标
        Metric customM = new Metric();
        customM.setId(201L);
        customM.setMetricKey("order_create_count");
        customM.setMetricAlias("创建订单量");
        customM.setUnit("笔");

        MetricGroup customG = new MetricGroup();
        customG.setMetricGroupId(20L);
        customG.setMetricGroupKey("biz_order");
        customG.setMetricGroupCategory("CUSTOM");
        customG.setMetrics(List.of(customM));

        MetricGroupData customData = new MetricGroupData();
        customData.setList(List.of(customG));
        MetricGroupResult customResult = new MetricGroupResult();
        customResult.setDat(customData);

        when(metricService.listAllMetricGroups(eq(""), eq("SYSTEM"))).thenReturn(sysResult);
        when(metricService.listAllMetricGroups(eq("order-service"), eq("CUSTOM"))).thenReturn(customResult);

        // 1. 自定义指标命中（携带指标组英文名）
        Optional<MetricAliasResolver.ResolvedMetric> resolvedCustom = resolver.resolve("biz_order", "创建订单量", "order-service");
        assertTrue(resolvedCustom.isPresent());
        assertEquals(20L, resolvedCustom.get().getMetricGroupId());
        assertEquals(201L, resolvedCustom.get().getMetricId());
        assertEquals("创建订单量", resolvedCustom.get().getMetricAlias());

        // 2. 自定义指标未定义时，可回退匹配系统指标
        Optional<MetricAliasResolver.ResolvedMetric> resolvedSys = resolver.resolve("qps", "order-service");
        assertTrue(resolvedSys.isPresent());
        assertEquals(10L, resolvedSys.get().getMetricGroupId());
        assertEquals(101L, resolvedSys.get().getMetricId());
    }

    @Test
    @DisplayName("未查找到对应指标时，返回 Empty")
    void resolveMetric_notFound() {
        when(metricService.listAllMetricGroups(anyString(), anyString())).thenReturn(new MetricGroupResult());

        Optional<MetricAliasResolver.ResolvedMetric> resolved = resolver.resolve("non_existent_metric", "");
        assertFalse(resolved.isPresent());
    }

    @Test
    @DisplayName("获取分类指标元数据定义：按 APM、HOST、PASS、FRONT、CUSTOM 归集")
    void getCategorizedMetrics() {
        Metric m1 = new Metric();
        m1.setId(1L);
        m1.setMetricKey("jvm_heap");
        m1.setMetricAlias("JVM堆内存");

        MetricGroup g1 = new MetricGroup();
        g1.setMetricGroupId(10L);
        g1.setMetricGroupCategory("APM");
        g1.setMetrics(List.of(m1));

        Metric m2 = new Metric();
        m2.setId(2L);
        m2.setMetricKey("node_cpu");
        m2.setMetricAlias("宿主机CPU");

        MetricGroup g2 = new MetricGroup();
        g2.setMetricGroupId(11L);
        g2.setMetricGroupCategory("HOST");
        g2.setMetrics(List.of(m2));

        MetricGroupData sysData = new MetricGroupData();
        sysData.setList(List.of(g1, g2));
        MetricGroupResult sysResult = new MetricGroupResult();
        sysResult.setDat(sysData);

        // 自定义指标
        Metric m3 = new Metric();
        m3.setId(3L);
        m3.setMetricKey("biz_pay_amt");
        m3.setMetricAlias("支付总金额");

        MetricGroup g3 = new MetricGroup();
        g3.setMetricGroupId(20L);
        g3.setMetricGroupKey("biz_pay");
        g3.setMetricGroupCategory("CUSTOM");
        g3.setMetrics(List.of(m3));

        MetricGroupData customData = new MetricGroupData();
        customData.setList(List.of(g3));
        MetricGroupResult customResult = new MetricGroupResult();
        customResult.setDat(customData);

        when(metricService.listAllMetricGroups(eq(""), eq("SYSTEM"))).thenReturn(sysResult);
        when(metricService.listAllMetricGroups(eq("pay-service"), eq("CUSTOM"))).thenReturn(customResult);

        CategorizedMetricsResult result = resolver.getCategorizedMetrics("pay-service");

        assertNotNull(result);
        assertEquals("pay-service", result.getServiceName());
        assertEquals(2, result.getTotalSystemMetrics());
        assertEquals(1, result.getTotalCustomMetrics());

        assertEquals(1, result.getCategorizedGroups().get(MetricGroupCategory.APM).size());
        assertEquals(1, result.getCategorizedGroups().get(MetricGroupCategory.HOST).size());
        assertEquals(0, result.getCategorizedGroups().get(MetricGroupCategory.PASS).size());
        assertEquals(0, result.getCategorizedGroups().get(MetricGroupCategory.FRONT).size());
        assertEquals(1, result.getCategorizedGroups().get(MetricGroupCategory.CUSTOM).size());
    }
}
