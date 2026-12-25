package io.omnitracing.observation.observequeryservice.tool.support;

import io.omnitracing.observation.observequeryservice.model.metric.Metric;
import io.omnitracing.observation.observequeryservice.model.metric.MetricGroup;
import io.omnitracing.observation.observequeryservice.model.metric.MetricGroupCategory;
import io.omnitracing.observation.observequeryservice.model.metric.MetricGroupResult;
import io.omnitracing.observation.observequeryservice.service.MetricService;
import io.omnitracing.observation.observequeryservice.tool.dto.metric.CategorizedMetricsResult;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 语义化指标解析器：将智能体传入的指标组英文名与指标名（或标准黄金指标同义词）
 * 解析为已在语义元数据层建模的 (metricGroupId, metricId)
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class MetricAliasResolver {

    private final MetricService metricService;

    // 系统指标缓存 (SYSTEM)
    private volatile List<MetricGroup> systemMetricGroups = Collections.emptyList();
    // 全局系统指标 map: alias/key -> ResolvedMetric
    private final Map<String, ResolvedMetric> systemResolvedCache = new ConcurrentHashMap<>();
    // 按指标组英文名隔离的系统指标 map: groupKey -> (alias/key -> ResolvedMetric)
    private final Map<String, Map<String, ResolvedMetric>> systemGroupResolvedCache = new ConcurrentHashMap<>();
    private volatile long lastSystemCacheTime = 0L;

    // 应用自定义指标缓存 (CUSTOM)，按 targetId (serviceName) 隔离缓存
    private final Map<String, List<MetricGroup>> customMetricGroupsCache = new ConcurrentHashMap<>();
    // 按服务 targetId 的全局自定义指标 map: targetId -> (alias/key -> ResolvedMetric)
    private final Map<String, Map<String, ResolvedMetric>> customResolvedCache = new ConcurrentHashMap<>();
    // 按服务 targetId 及指标组英文名隔离的自定义指标 map: targetId -> (groupKey -> (alias/key -> ResolvedMetric))
    private final Map<String, Map<String, Map<String, ResolvedMetric>>> customGroupResolvedCache = new ConcurrentHashMap<>();
    private final Map<String, Long> customCacheTimes = new ConcurrentHashMap<>();

    private static final long CACHE_TTL_MS = 300_000L; // 5 分钟缓存

    // 常用标准黄金指标关键词同义词映射
    private static final Map<String, List<String>> SYNONYMS = new HashMap<>();

    static {
        SYNONYMS.put("cpu", List.of("cpu", "CPU利用率", "container_cpu_usage_percent", "cpu_usage", "cpu_utilization"));
        SYNONYMS.put("memory", List.of("mem", "内存", "memory", "container_memory_working_set_bytes", "memory_usage"));
        SYNONYMS.put("qps", List.of("qps", "QPS", "rps", "throughput", "请求量", "http_requests_total"));
        SYNONYMS.put("latency", List.of("latency", "耗时", "rt", "响应时间", "duration", "p99"));
        SYNONYMS.put("error_rate", List.of("error_rate", "错误率", "失败率", "err_rate", "error_percent"));
    }

    /**
     * 精确结合指标组英文名（metricGroupKey）与指标名（metricName）解析元数据，确保全局唯一性约束
     *
     * @param metricGroupKey 指标组英文名（如 apm_app, system_container 或业务自定义指标组 Key），可为空
     * @param metricName     指标名/Key/语义别名（如 container_cpu_usage_percent, cpu, order_payment_count 等）
     * @param targetId       目标微服务/租户 ID (对应 serviceName)，可为空
     * @return 解析结果
     */
    public Optional<ResolvedMetric> resolve(String metricGroupKey, String metricName, String targetId) {
        if (metricName == null || metricName.trim().isEmpty()) {
            return Optional.empty();
        }

        String queryMetric = metricName.trim().toLowerCase(Locale.ROOT);
        String queryGroup = (metricGroupKey != null && !metricGroupKey.trim().isEmpty())
                ? metricGroupKey.trim().toLowerCase(Locale.ROOT)
                : null;

        // 如果未单独传 metricGroupKey，但 metricName 中使用了 group/metric 或 group.metric 复合形式，自动拆解
        if (queryGroup == null) {
            if (queryMetric.contains("/")) {
                int idx = queryMetric.indexOf('/');
                queryGroup = queryMetric.substring(0, idx).trim();
                queryMetric = queryMetric.substring(idx + 1).trim();
            } else if (queryMetric.contains(".")) {
                int idx = queryMetric.indexOf('.');
                queryGroup = queryMetric.substring(0, idx).trim();
                queryMetric = queryMetric.substring(idx + 1).trim();
            }
        }

        // 1. 如果指定了 targetId (serviceName)，优先在自定义指标中检索
        if (targetId != null && !targetId.trim().isEmpty()) {
            String cleanTarget = targetId.trim();
            refreshCustomCacheIfNeeded(cleanTarget);

            if (queryGroup != null) {
                Map<String, Map<String, ResolvedMetric>> serviceGroupMap = customGroupResolvedCache.get(cleanTarget);
                if (serviceGroupMap != null && serviceGroupMap.containsKey(queryGroup)) {
                    Map<String, ResolvedMetric> groupMetrics = serviceGroupMap.get(queryGroup);
                    Optional<ResolvedMetric> customResolved = findInMap(groupMetrics, queryMetric, false);
                    if (customResolved.isPresent()) {
                        return customResolved;
                    }
                }
            } else {
                Map<String, ResolvedMetric> customMap = customResolvedCache.getOrDefault(cleanTarget, Collections.emptyMap());
                Optional<ResolvedMetric> customResolved = findInMap(customMap, queryMetric, false);
                if (customResolved.isPresent()) {
                    return customResolved;
                }
            }
        }

        // 2. 在系统全局指标中检索
        refreshSystemCacheIfNeeded();
        if (queryGroup != null) {
            if (systemGroupResolvedCache.containsKey(queryGroup)) {
                Map<String, ResolvedMetric> groupMetrics = systemGroupResolvedCache.get(queryGroup);
                return findInMap(groupMetrics, queryMetric, true);
            }
            // 若显式传入了未知的指标组 Key，且在系统与自定义均未命中，返回 empty 阻止串组匹配
            return Optional.empty();
        }

        // 3. 未指定指标组英文名时的全局回退检索 (精确 -> 同义词 -> 模糊包含)
        return findInMap(systemResolvedCache, queryMetric, true);
    }

    /**
     * 重载方法：未指定指标组英文名时调用，向后兼容现有调用
     */
    public Optional<ResolvedMetric> resolve(String metricName, String targetId) {
        return resolve(null, metricName, targetId);
    }

    /**
     * 查询指定指标组下所有可用的指标 Key 与别名，用于报错时的精细化引导
     */
    public List<String> listAvailableAliasesInGroup(String metricGroupKey, String targetId) {
        if (metricGroupKey == null || metricGroupKey.trim().isEmpty()) {
            return listAvailableAliases(targetId);
        }
        String cleanGroup = metricGroupKey.trim().toLowerCase(Locale.ROOT);

        if (targetId != null && !targetId.trim().isEmpty()) {
            String cleanTarget = targetId.trim();
            refreshCustomCacheIfNeeded(cleanTarget);
            Map<String, Map<String, ResolvedMetric>> serviceGroupMap = customGroupResolvedCache.get(cleanTarget);
            if (serviceGroupMap != null && serviceGroupMap.containsKey(cleanGroup)) {
                return serviceGroupMap.get(cleanGroup).values().stream()
                        .map(ResolvedMetric::getMetricKey)
                        .distinct()
                        .toList();
            }
        }

        refreshSystemCacheIfNeeded();
        if (systemGroupResolvedCache.containsKey(cleanGroup)) {
            return systemGroupResolvedCache.get(cleanGroup).values().stream()
                    .map(ResolvedMetric::getMetricKey)
                    .distinct()
                    .toList();
        }

        return Collections.emptyList();
    }

    /**
     * 获取按分类归集的指标元数据定义（系统指标 + 指定微服务的应用自定义指标）
     *
     * @param serviceName 微服务名称，可选
     * @return 分类归集的指标元数据结果
     */
    public CategorizedMetricsResult getCategorizedMetrics(String serviceName) {
        refreshSystemCacheIfNeeded();

        Map<MetricGroupCategory, List<MetricGroup>> categorizedGroups = new LinkedHashMap<>();
        for (MetricGroupCategory cat : MetricGroupCategory.values()) {
            categorizedGroups.put(cat, new ArrayList<>());
        }

        int systemCount = 0;
        for (MetricGroup group : systemMetricGroups) {
            MetricGroupCategory cat = MetricGroupCategory.fromCode(group.getMetricGroupCategory());
            if (cat == null) {
                cat = MetricGroupCategory.APM;
            }
            categorizedGroups.get(cat).add(group);
            if (group.getMetrics() != null) {
                systemCount += group.getMetrics().size();
            }
        }

        int customCount = 0;
        String cleanServiceName = (serviceName != null && !serviceName.trim().isEmpty()) ? serviceName.trim() : null;
        if (cleanServiceName != null) {
            refreshCustomCacheIfNeeded(cleanServiceName);
            List<MetricGroup> customGroups = customMetricGroupsCache.getOrDefault(cleanServiceName, Collections.emptyList());
            categorizedGroups.get(MetricGroupCategory.CUSTOM).addAll(customGroups);
            for (MetricGroup group : customGroups) {
                if (group.getMetrics() != null) {
                    customCount += group.getMetrics().size();
                }
            }
        }

        return CategorizedMetricsResult.builder()
                .serviceName(cleanServiceName)
                .categorizedGroups(categorizedGroups)
                .totalSystemMetrics(systemCount)
                .totalCustomMetrics(customCount)
                .build();
    }

    /**
     * 获取所有可用的指标别名列表（用于智能体提示）
     */
    public List<String> listAvailableAliases(String targetId) {
        refreshSystemCacheIfNeeded();
        Set<String> aliases = new LinkedHashSet<>(SYNONYMS.keySet());
        for (ResolvedMetric rm : systemResolvedCache.values()) {
            if (rm.getMetricAlias() != null && !rm.getMetricAlias().isEmpty()) {
                aliases.add(rm.getMetricAlias());
            }
        }
        if (targetId != null && !targetId.trim().isEmpty()) {
            String cleanTarget = targetId.trim();
            refreshCustomCacheIfNeeded(cleanTarget);
            Map<String, ResolvedMetric> customMap = customResolvedCache.getOrDefault(cleanTarget, Collections.emptyMap());
            for (ResolvedMetric rm : customMap.values()) {
                if (rm.getMetricAlias() != null && !rm.getMetricAlias().isEmpty()) {
                    aliases.add(rm.getMetricAlias());
                }
            }
        }
        return new ArrayList<>(aliases);
    }

    private Optional<ResolvedMetric> findInMap(Map<String, ResolvedMetric> map, String queryKey, boolean checkSynonyms) {
        if (map == null || map.isEmpty()) {
            return Optional.empty();
        }

        // 1. 精确匹配（key 或 alias）
        if (map.containsKey(queryKey)) {
            return Optional.of(map.get(queryKey));
        }

        // 2. 同义词匹配 (针对系统指标黄金概念)
        if (checkSynonyms) {
            for (Map.Entry<String, List<String>> entry : SYNONYMS.entrySet()) {
                String concept = entry.getKey();
                List<String> synList = entry.getValue();

                boolean matchesConcept = concept.equalsIgnoreCase(queryKey) ||
                        synList.stream().anyMatch(s -> s.equalsIgnoreCase(queryKey));

                if (matchesConcept) {
                    for (String syn : synList) {
                        for (Map.Entry<String, ResolvedMetric> e : map.entrySet()) {
                            if (e.getKey().contains(syn.toLowerCase(Locale.ROOT)) ||
                                    (e.getValue().getMetricAlias() != null && e.getValue().getMetricAlias().toLowerCase(Locale.ROOT).contains(syn.toLowerCase(Locale.ROOT)))) {
                                return Optional.of(e.getValue());
                            }
                        }
                    }
                }
            }
        }

        // 3. 模糊包含匹配
        for (Map.Entry<String, ResolvedMetric> e : map.entrySet()) {
            if (e.getKey().contains(queryKey) ||
                    (e.getValue().getMetricAlias() != null && e.getValue().getMetricAlias().toLowerCase(Locale.ROOT).contains(queryKey))) {
                return Optional.of(e.getValue());
            }
        }

        return Optional.empty();
    }

    private synchronized void refreshSystemCacheIfNeeded() {
        long now = System.currentTimeMillis();
        if (now - lastSystemCacheTime < CACHE_TTL_MS && !systemMetricGroups.isEmpty()) {
            return;
        }

        try {
            MetricGroupResult groupResult = metricService.listAllMetricGroups("", "SYSTEM");
            List<MetricGroup> groups = new ArrayList<>();
            Map<String, ResolvedMetric> globalMap = new HashMap<>();
            Map<String, Map<String, ResolvedMetric>> groupMap = new HashMap<>();

            if (groupResult != null && groupResult.getDat() != null && groupResult.getDat().getList() != null) {
                groups = groupResult.getDat().getList();
                for (MetricGroup group : groups) {
                    Map<String, ResolvedMetric> currentGroupMetrics = new HashMap<>();
                    populateResolvedMetrics(group, globalMap, currentGroupMetrics);
                    if (group.getMetricGroupKey() != null && !group.getMetricGroupKey().trim().isEmpty()) {
                        groupMap.put(group.getMetricGroupKey().trim().toLowerCase(Locale.ROOT), currentGroupMetrics);
                    }
                }
            }
            systemMetricGroups = groups;
            systemResolvedCache.clear();
            systemResolvedCache.putAll(globalMap);
            systemGroupResolvedCache.clear();
            systemGroupResolvedCache.putAll(groupMap);
            lastSystemCacheTime = now;
        } catch (Exception e) {
            log.warn("刷新系统指标语义元数据缓存失败", e);
        }
    }

    private synchronized void refreshCustomCacheIfNeeded(String targetId) {
        if (targetId == null || targetId.trim().isEmpty()) {
            return;
        }
        String cleanTarget = targetId.trim();
        long now = System.currentTimeMillis();
        Long lastTime = customCacheTimes.get(cleanTarget);
        if (lastTime != null && (now - lastTime < CACHE_TTL_MS) && customMetricGroupsCache.containsKey(cleanTarget)) {
            return;
        }

        try {
            MetricGroupResult groupResult = metricService.listAllMetricGroups(cleanTarget, "CUSTOM");
            List<MetricGroup> groups = new ArrayList<>();
            Map<String, ResolvedMetric> globalMap = new HashMap<>();
            Map<String, Map<String, ResolvedMetric>> groupMap = new HashMap<>();

            if (groupResult != null && groupResult.getDat() != null && groupResult.getDat().getList() != null) {
                groups = groupResult.getDat().getList();
                for (MetricGroup group : groups) {
                    Map<String, ResolvedMetric> currentGroupMetrics = new HashMap<>();
                    populateResolvedMetrics(group, globalMap, currentGroupMetrics);
                    if (group.getMetricGroupKey() != null && !group.getMetricGroupKey().trim().isEmpty()) {
                        groupMap.put(group.getMetricGroupKey().trim().toLowerCase(Locale.ROOT), currentGroupMetrics);
                    }
                }
            }
            customMetricGroupsCache.put(cleanTarget, groups);
            customResolvedCache.put(cleanTarget, globalMap);
            customGroupResolvedCache.put(cleanTarget, groupMap);
            customCacheTimes.put(cleanTarget, now);
        } catch (Exception e) {
            log.warn("刷新应用自定义指标语义元数据缓存失败: targetId={}", cleanTarget, e);
        }
    }

    private void populateResolvedMetrics(MetricGroup group, Map<String, ResolvedMetric> globalMap,
                                         Map<String, ResolvedMetric> currentGroupMap) {
        if (group.getMetrics() != null) {
            for (Metric m : group.getMetrics()) {
                ResolvedMetric rm = ResolvedMetric.builder()
                        .metricGroupId(group.getMetricGroupId())
                        .metricId(m.getId())
                        .metricGroupKey(group.getMetricGroupKey())
                        .metricKey(m.getMetricKey())
                        .metricAlias(m.getMetricAlias() != null ? m.getMetricAlias() : m.getMetricKey())
                        .unit(m.getUnit() != null ? m.getUnit() : "")
                        .build();

                if (m.getMetricKey() != null) {
                    String k = m.getMetricKey().toLowerCase(Locale.ROOT);
                    globalMap.put(k, rm);
                    currentGroupMap.put(k, rm);
                }
                if (m.getMetricAlias() != null) {
                    String a = m.getMetricAlias().toLowerCase(Locale.ROOT);
                    globalMap.put(a, rm);
                    currentGroupMap.put(a, rm);
                }
            }
        }
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ResolvedMetric {
        private Long metricGroupId;
        private Long metricId;
        private String metricGroupKey;
        private String metricKey;
        private String metricAlias;
        private String unit;
    }
}
