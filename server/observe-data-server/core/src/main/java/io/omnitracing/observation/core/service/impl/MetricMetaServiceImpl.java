package io.omnitracing.observation.core.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import io.omnitracing.observation.core.common.base.BusinessException;
import io.omnitracing.observation.core.common.enums.ErrorCode;
import io.omnitracing.observation.core.mapper.MetricGroupMapper;
import io.omnitracing.observation.core.mapper.MetricLabelMapper;
import io.omnitracing.observation.core.mapper.MetricRegistryMapper;
import io.omnitracing.observation.core.model.metric.MetricGroup;
import io.omnitracing.observation.core.model.metric.MetricLabel;
import io.omnitracing.observation.core.model.metric.MetricRegistry;
import io.omnitracing.observation.core.service.MetricMetaService;
import io.omnitracing.observation.core.service.ObTargetService;
import io.omnitracing.observation.core.storage.metric.MetricStorage;
import io.omnitracing.observation.core.utils.RedisUtil;
import org.apache.logging.log4j.util.Strings;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * @create 2025/10/14 16:02
 * @description TODO
 */
@Service
public class MetricMetaServiceImpl implements MetricMetaService {

    private static final Logger log = LoggerFactory.getLogger(MetricMetaServiceImpl.class);
    @Autowired
    private RedisUtil redisUtil;

    @Autowired
    private MetricGroupMapper metricGroupMapper;

    @Autowired
    private MetricRegistryMapper metricRegistryMapper;

    @Autowired
    private MetricLabelMapper metricLabelMapper;

    @Autowired
    private ObTargetService obTargetService;

    @Autowired
    private MetricStorage metricStorage;

    @Value("${metric.group.redis.cache.minutes}")
    private Integer cacheMinute = 5;

    private static String MetricGroupCacheKeyFormat = "MetricGroupCache:%d";

    @Override
    public MetricGroup getMetricGroupById(long groupId) {
        String cacheKey = String.format(MetricGroupCacheKeyFormat, groupId);
        // 从缓存获取
        Optional<MetricGroup> metricGroupOptional = redisUtil.get(cacheKey, MetricGroup.class);
        if (metricGroupOptional.isPresent()) {
            MetricGroup cached = metricGroupOptional.get();
            // 缓存命中：做一次轻量版本校验，判断 metric_registry 是否已被外部系统更新
            if (!isRegistryStale(groupId, cached)) {
                return cached;
            }
            log.info("metric group cache stale for groupId:{}, refreshing from db", groupId);
            redisUtil.delete(cacheKey);
        }
        return loadAndCacheMetricGroup(groupId);
    }

    /**
     * 从 DB 加载完整 MetricGroup（含 registries、labels、target 补充及 label 富化），并写入缓存。
     */
    private MetricGroup loadAndCacheMetricGroup(long groupId) {
        MetricGroup metricGroup = getMetricGroupFromDb(groupId);
        if (Objects.isNull(metricGroup)) {
            return null;
        }

        if (Strings.isNotEmpty(metricGroup.getTargetId())) {
            metricGroup.setTargetType(obTargetService.getObTargetType(metricGroup.getTargetId()));
        }

        // 补充metric自身的label,根据key聚合
        Map<String, List<MetricRegistry>> metricKeyListMap = metricGroup.getMetricRegistries().stream()
                .filter(metric -> Strings.isNotEmpty(metric.getMetricKey())).collect(Collectors.groupingBy(MetricRegistry::getMetricKey));
        metricKeyListMap.keySet().parallelStream().forEach(metricKey->{
            Set<String> labels = getMetricLabel(metricGroup.getTargetId(),metricGroup.getTargetType(), metricKey);
            metricKeyListMap.get(metricKey).forEach(metricRegistry -> metricRegistry.setLabelKey(labels));
        });

        // 记录当前已加载 metric_registry 版本信息
        fillRegistrySnapshot(metricGroup);

        redisUtil.set(String.format(MetricGroupCacheKeyFormat, groupId), metricGroup, cacheMinute, TimeUnit.MINUTES);
        return metricGroup;
    }

    /**
     * 判断缓存中的 MetricGroup 是否已过期（下属 metric_registry 发生了更新/新增/删除）。
     * 通过一次轻量聚合查询获取当前 DB 快照，与缓存中记录的快照做比对。
     * 校验失败（异常）时保守返回 false，避免异常影响正常业务链路。
     */
    private boolean isRegistryStale(long groupId, MetricGroup cached) {
        try {
            RegistrySnapshot dbSnapshot = queryRegistrySnapshot(groupId);
            // 数量变化 → 有新增/删除
            if (!Objects.equals(dbSnapshot.count, cached.getCacheRegistryCount())) {
                return true;
            }
            // 最大 update_at 变化 → 有更新
            Date cachedMaxUpdateAt = cached.getCacheRegistryVersionAt();
            if (dbSnapshot.maxUpdateAt == null && cachedMaxUpdateAt == null) {
                return false;
            }
            if (dbSnapshot.maxUpdateAt == null || cachedMaxUpdateAt == null) {
                return true;
            }
            return dbSnapshot.maxUpdateAt.after(cachedMaxUpdateAt);
        } catch (Exception e) {
            log.warn("check metric registry stale failed for groupId:{}, fallback to cache. err:{}", groupId, e.getMessage());
            return false;
        }
    }

    /**
     * 加载 MetricGroup 时，从已加载的 metricRegistries 中直接计算快照，作为缓存版本标记。
     * 无需额外查 DB，且避免了 selectMaps 的 key 大小写不可靠问题。
     */
    private void fillRegistrySnapshot(MetricGroup metricGroup) {
        List<MetricRegistry> registries = metricGroup.getMetricRegistries();
        if (registries == null || registries.isEmpty()) {
            metricGroup.setCacheRegistryVersionAt(null);
            metricGroup.setCacheRegistryCount(0L);
            return;
        }
        Date maxUpdateAt = registries.stream()
                .map(MetricRegistry::getUpdateAt)
                .filter(Objects::nonNull)
                .max(Date::compareTo)
                .orElse(null);
        metricGroup.setCacheRegistryVersionAt(maxUpdateAt);
        metricGroup.setCacheRegistryCount((long) registries.size());
    }

    /**
     * 轻量查询 DB 中 metric_registry 的版本快照，用于与缓存比对。
     * 使用 selectList 只查 update_at 字段，再用 Java 计算 MAX 和 COUNT，
     * 规避 selectMaps 返回的 Map key 大小写不可靠问题。
     */
    private RegistrySnapshot queryRegistrySnapshot(long groupId) {
        LambdaQueryWrapper<MetricRegistry> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(MetricRegistry::getUpdateAt)
                .eq(MetricRegistry::getMetricGroupId, groupId)
                .eq(MetricRegistry::getDeleted, 0);
        List<MetricRegistry> registries = metricRegistryMapper.selectList(wrapper);
        RegistrySnapshot snapshot = new RegistrySnapshot();
        snapshot.count = (long) registries.size();
        snapshot.maxUpdateAt = registries.stream()
                .map(MetricRegistry::getUpdateAt)
                .filter(Objects::nonNull)
                .max(Date::compareTo)
                .orElse(null);
        return snapshot;
    }

    /**
     * metric_registry 表版本快照。
     */
    private static class RegistrySnapshot {
        Date maxUpdateAt;
        Long count = 0L;
    }

    @Override
    public MetricRegistry getMetricRegistryById(long metricId) {
        return new MetricRegistry();
    }

    private MetricGroup getMetricGroupFromDb(long groupId){
        try {
            MetricGroup metricGroup = metricGroupMapper.selectById(groupId);
            if (Objects.isNull(metricGroup)) {
                return null;
            }
            LambdaQueryWrapper<MetricRegistry> queryMetricWrapper = new LambdaQueryWrapper<>();
            queryMetricWrapper.eq(MetricRegistry::getMetricGroupId, groupId);
            List<MetricRegistry> metricRegistries = metricRegistryMapper.selectList(queryMetricWrapper);
            metricGroup.setMetricRegistries(metricRegistries);

            LambdaQueryWrapper<MetricLabel> queryMetricLabelWrapper = new LambdaQueryWrapper<>();
            queryMetricLabelWrapper.eq(MetricLabel::getMetricGroupId, groupId);
            List<MetricLabel> metricLabels = metricLabelMapper.selectList(queryMetricLabelWrapper);
            metricGroup.setMetricLabels(metricLabels);
            return metricGroup;
        }catch (Exception e){
            log.error("getMetricGroupFromDb exception:{}", e.getMessage());
            throw new BusinessException(ErrorCode.METRIC_GROUP_ERROR.getCode(), "get metric group exception : " + e.getMessage());
        }
    }
    private Set<String> getMetricLabel(String targetId, String targetType, String metricKey){
        if (Strings.isEmpty(metricKey)) {
            return Collections.emptySet();
        }
        List<String> labels = metricStorage.queryMetricLabels(targetId, targetType , Collections.singletonList(metricKey));
        if (CollectionUtils.isEmpty(labels)){
            return Collections.emptySet();
        }
        return new HashSet<>(labels);
    }
}
