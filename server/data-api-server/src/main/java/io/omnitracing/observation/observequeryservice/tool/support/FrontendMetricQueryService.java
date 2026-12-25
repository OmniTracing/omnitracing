package io.omnitracing.observation.observequeryservice.tool.support;

import io.omnitracing.observation.observequeryservice.model.metric.LabelFilter;
import io.omnitracing.observation.observequeryservice.model.metric.MetricSeriesData;
import io.omnitracing.observation.observequeryservice.model.metric.MetricSeriesQueryRequest;
import io.omnitracing.observation.observequeryservice.service.MetricService;
import io.omnitracing.observation.observequeryservice.tool.support.MetricAliasResolver.ResolvedMetric;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * 前端聚合工具的指标查询：把聚合清单中的指标定义转成结构化指标查询请求。
 *
 * <p>metricGroupId / metricId 不写死，每次查询由 {@link MetricAliasResolver}
 * 依据 (metricGroupKey, metricKey) 从语义元数据层解析，命中其 5 分钟本地缓存。
 *
 * <p>该类只服务聚合场景，不承担指标查询的准入校验。
 */
@Component
@RequiredArgsConstructor
public class FrontendMetricQueryService {

    private final MetricService metricService;
    private final MetricAliasResolver metricAliasResolver;
    private final FrontendMetricRegistry metricRegistry;

    public record FetchedMetric(FrontendMetricRegistry.MetricDef definition,
                                ResolvedMetric resolved,
                                int step,
                                MetricSeriesData data) {
    }

    public FetchedMetric fetch(FrontendMetricRegistry.MetricDef definition,
                               String service,
                               String namespace,
                               long start,
                               long end,
                               Integer stepOverride,
                               List<String> groupBy) {
        validateGroupBy(definition, groupBy);
        ResolvedMetric resolved = resolveMetric(definition, service);
        int step = FrontendMcpSupport.resolveMetricStep(definition.computeType(), start, end, stepOverride);

        MetricSeriesQueryRequest.MetricSeriesQueryRequestBuilder builder = MetricSeriesQueryRequest.builder()
                .metricGroupId(resolved.getMetricGroupId())
                .metricId(resolved.getMetricId())
                .namespace(namespace)
                .startTime(start)
                .endTime(end)
                .step(step)
                .labelFilters(List.of(new LabelFilter(metricRegistry.serviceLabel(), "=", List.of(service))));
        if (groupBy != null && !groupBy.isEmpty()) {
            builder.groupBy(groupBy);
        }

        MetricSeriesData data = metricService.queryMetricSeries(builder.build());
        if (data == null) {
            throw new IllegalStateException("指标查询返回为空: " + definition.metricKey());
        }
        return new FetchedMetric(definition, resolved, step, data);
    }

    public Map<String, Object> describe(FetchedMetric fetched) {
        FrontendMetricRegistry.MetricDef definition = fetched.definition();
        ResolvedMetric resolved = fetched.resolved();
        Map<String, Object> ref = new LinkedHashMap<>();
        ref.put("metricKey", definition.metricKey());
        ref.put("metricAlias", definition.alias());
        ref.put("metricGroupKey", definition.metricGroupKey());
        ref.put("metricGroupId", resolved == null ? null : resolved.getMetricGroupId());
        ref.put("metricId", resolved == null ? null : resolved.getMetricId());
        ref.put("step", fetched.step());
        return ref;
    }

    /**
     * 仅校验 groupBy 是否在清单声明的标签白名单内；清单未声明标签时不限制。
     */
    private void validateGroupBy(FrontendMetricRegistry.MetricDef definition, List<String> groupBy) {
        if (groupBy == null || groupBy.isEmpty()) {
            return;
        }
        Set<String> labels = definition.labels() == null ? Set.of() : definition.labels();
        if (labels.isEmpty()) {
            return;
        }
        List<String> invalid = new ArrayList<>();
        for (String key : groupBy) {
            if (key == null || !labels.contains(key)) {
                invalid.add(key);
            }
        }
        if (!invalid.isEmpty()) {
            throw new IllegalArgumentException("指标 " + definition.metricKey()
                    + " 不支持按 " + String.join(",", invalid) + " 分组，可用标签："
                    + String.join(",", new LinkedHashSet<>(labels)));
        }
    }

    /**
     * 从语义元数据层解析 (metricGroupId, metricId)。
     * 解析失败时抛出带引导信息的异常，避免直接抛 "metric group not found" 这种难以定位的底层报错。
     */
    private ResolvedMetric resolveMetric(FrontendMetricRegistry.MetricDef definition, String service) {
        Optional<ResolvedMetric> resolvedOpt = metricAliasResolver.resolve(
                definition.metricGroupKey(), definition.metricKey(), service);
        ResolvedMetric resolved = resolvedOpt.orElseThrow(() -> new IllegalStateException(
                String.format("语义元数据层未登记指标 '%s'（指标组 '%s'），服务 '%s' 下该指标的可用 Key/别名：%s",
                        definition.metricKey(), definition.metricGroupKey(), service,
                        metricAliasResolver.listAvailableAliasesInGroup(definition.metricGroupKey(), service))));

        if (resolved.getMetricGroupId() == null || resolved.getMetricId() == null) {
            throw new IllegalStateException(String.format(
                    "指标 '%s' 在语义元数据层缺少 metricGroupId 或 metricId，无法发起时序查询", definition.metricKey()));
        }
        return resolved;
    }
}
