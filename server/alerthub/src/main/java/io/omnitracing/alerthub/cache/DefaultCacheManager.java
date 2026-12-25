package io.omnitracing.alerthub.cache;

import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.LoadingCache;
import com.google.common.collect.Maps;
import com.google.common.collect.Sets;
import io.omnitracing.alerthub.async.event.AlertEvent;
import io.omnitracing.alerthub.cache.object.*;
import io.omnitracing.alerthub.service.FilterRuleService;
import org.apache.commons.codec.binary.Hex;
import org.apache.commons.codec.digest.DigestUtils;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.redisson.api.*;
import org.redisson.api.listener.MessageListener;
import org.redisson.client.codec.StringCodec;
import org.redisson.codec.JsonJacksonCodec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.util.function.Tuple2;
import reactor.util.function.Tuples;

import javax.annotation.PostConstruct;
import javax.annotation.Resource;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.TimeUnit;

import static com.google.common.base.Preconditions.checkArgument;
import static com.google.common.base.Preconditions.checkNotNull;
import static io.omnitracing.alerthub.async.event.AlertEvent.*;
import static io.omnitracing.alerthub.cache.CacheKey.*;
import static io.omnitracing.alerthub.cache.L1CacheType.*;
import static io.omnitracing.alerthub.cache.object.ActiveIncident.SELECTABLE_ATTRS;
import static io.omnitracing.alerthub.util.ValueExtractor.extractValues;
import static java.util.Arrays.asList;
import static org.apache.commons.lang3.StringUtils.*;

/**
 * TODO 容错处理
 */
@Component
public class DefaultCacheManager implements CacheManager {

    private static final Logger log = LoggerFactory.getLogger(DefaultCacheManager.class);

    @Resource
    private RedissonClient                              redisson;

    @Resource
    private FilterRuleService                           ruleConfigureService;

    // 告警聚合规则本地缓存
    private LoadingCache<Long, GroupRuleConfig>         groupRuleCache;

    // 告警收敛规则本地缓存
    private LoadingCache<Long, FlappingRuleConfig>      flappingRuleCache;

    // 告警抑制规则本地缓存
    private LoadingCache<Long, List<InhibitRuleConfig>> inhibitRulesCache;

    // 告警静默规则本地缓存
    private LoadingCache<Long, List<SilenceRuleConfig>> silenceRulesCache;

    // 活跃故障详情本地一级缓存：按 groupId 分片
    private final Map<Long, LoadingCache<String, ActiveIncident>> incidentInfoCache = Maps.newConcurrentMap();

    // 活跃故障本地一级缓存
    private final Map<Long, LoadingCache<Tuple2<String, String>, Set<String>>> attrIdxCache = Maps.newConcurrentMap();
    private final Map<Long, LoadingCache<Tuple2<String, String>, Set<String>>> labelIdxCache = Maps.newConcurrentMap();

    // Ignore Cache Lables
    private final List<String> IGNORE_CACHE_LABEL_KEYS = Arrays.asList(
            LOG_SAMPLE,
            LOG_TIME_LABEL,
            LOG_MSG_LABEL,
            LOG_STREAM_LABEL,
            LOG_STREAM_ID_LABEL,
            EAGLEEYE_VERSION_LABEL,
            __NAME__GROUP,
            TRIGGER_VALUE_LABEL,
            TRACE_ID_LABEL,
            SPAN_ID_LABEL,
            WINDOW_COUNTER_LABEL
    );

    @PostConstruct
    public void init() {
        subscribeCacheEvictionEvent((channel, msg) -> {
            long gid = msg.getGroupId();
            switch (msg.getRuleType())
            {
                case GROUP_RULE:
                    this.invalidGroupRuleCache(gid, false);
                    break;
                case FLAPPING_RULE:
                    this.invalidFlappingRuleCache(gid, false);
                    break;
                case INHIBIT_RULE:
                    this.invalidInhibitRuleCache(gid, false);
                    break;
                case SILENCE_RULE:
                    this.invalidSilenceRuleCache(gid, false);
                    break;
            }
        });
    }

    private LoadingCache<Tuple2<String, String>, Set<String>> getAttrIndexCache(Long group) {
        return attrIdxCache.computeIfAbsent(group, gid -> Caffeine.newBuilder()
                .maximumSize(10000)
                .expireAfterAccess(Duration.ofHours(1))
                .build(tuple2 -> {
                    RSetMultimap<String, String> map = redisson.getSetMultimap(
                            ACTIVE_INCIDENT_BY_ATTR.format(gid + "", tuple2.getT1()));
                    return map.get(tuple2.getT2());
                }));
    }

    private LoadingCache<Tuple2<String, String>, Set<String>> getLabelIndexCache(Long group) {
        return labelIdxCache.computeIfAbsent(group, gid -> Caffeine.newBuilder()
                .maximumSize(10000)
                .expireAfterAccess(Duration.ofHours(1))
                .build(tuple2 -> {
                    RSetMultimap<String, String> map = redisson.getSetMultimap(
                            ACTIVE_INCIDENT_BY_LABEL.format(gid + "", tuple2.getT1()));
                    return map.get(tuple2.getT2());
                }));
    }

    private LoadingCache<String, ActiveIncident> getIncidentInfoCache(Long group) {
        return incidentInfoCache.computeIfAbsent(group, gid -> Caffeine.newBuilder()
                .maximumSize(10000)
                .expireAfterWrite(Duration.ofMinutes(1))
                .build(iid -> {
                    RMap<String, ActiveIncident> aiMap = redisson.getMap(INCIDENT_INFO.format(gid + ""), JsonJacksonCodec.INSTANCE);
                    return aiMap.get(iid);
                }));
    }

    private synchronized LoadingCache<Long, GroupRuleConfig> getGroupRuleCache() {
        if (groupRuleCache == null) {
            groupRuleCache = Caffeine.newBuilder()
                    .maximumSize(1000)
                    .expireAfterWrite(5, TimeUnit.MINUTES)
                    .build(ruleConfigureService::queryGroupRule);
        }
        return this.groupRuleCache;
    }

    private synchronized LoadingCache<Long, FlappingRuleConfig> getFlappingRuleCache() {
        if (flappingRuleCache == null) {
            flappingRuleCache = Caffeine.newBuilder()
                    .maximumSize(1000)
                    .expireAfterWrite(5, TimeUnit.MINUTES)
                    .build(ruleConfigureService::queryFlappingRule);
        }
        return this.flappingRuleCache;
    }

    private synchronized LoadingCache<Long, List<InhibitRuleConfig>> getInhibitRulesCache() {
        if (inhibitRulesCache == null) {
            inhibitRulesCache = Caffeine.newBuilder()
                    .maximumSize(1000)
                    .expireAfterWrite(5, TimeUnit.MINUTES)
                    .build(ruleConfigureService::queryInhibitRules);
        }
        return this.inhibitRulesCache;
    }

    private synchronized LoadingCache<Long, List<SilenceRuleConfig>> getSilenceRulesCache() {
        if (silenceRulesCache == null) {
            silenceRulesCache = Caffeine.newBuilder()
                    .maximumSize(1000)
                    .expireAfterWrite(5, TimeUnit.MINUTES)
                    .build(ruleConfigureService::querySilenceRules);
        }
        return this.silenceRulesCache;
    }

    private void broadcastCacheEvictionEvent(EvictL1RuleCacheBroadcastEvent event) {
        RTopic topic = redisson.getTopic(RULE_CACHE_EVICTION_TOPIC.format(), JsonJacksonCodec.INSTANCE);
        topic.publishAsync(event).whenComplete((msgId, throwable) -> {
            if (throwable != null) {
                log.error("broadcast cache eviction event exception", throwable);
            }
        });
    }

    private void subscribeCacheEvictionEvent(MessageListener<EvictL1RuleCacheBroadcastEvent> listener) {
        RTopic topic = redisson.getTopic(RULE_CACHE_EVICTION_TOPIC.format(), JsonJacksonCodec.INSTANCE);
        topic.addListenerAsync(EvictL1RuleCacheBroadcastEvent.class, listener)
                .whenComplete((integer, throwable) -> {
                    if (throwable != null) {
                        log.error("subscribe cache eviction event exception", throwable);
                    }
                });
    }

    @Override
    public GroupRuleConfig getGroupRule(Long groupId) {
        return getGroupRuleCache().get(groupId);
    }

    @Override
    public void invalidGroupRuleCache(long groupId, boolean broadcast) {
        this.getGroupRuleCache().invalidate(groupId);
        if (broadcast) {
            broadcastCacheEvictionEvent(EvictL1RuleCacheBroadcastEvent.toRuleCacheEvictionEvent(groupId, GROUP_RULE));
        }
    }

    @Override
    public FlappingRuleConfig getFlappingRule(Long groupId) {
        return getFlappingRuleCache().get(groupId);
    }

    @Override
    public void invalidFlappingRuleCache(long groupId, boolean broadcast) {
        this.getFlappingRuleCache().invalidate(groupId);
        if (broadcast) {
            broadcastCacheEvictionEvent(EvictL1RuleCacheBroadcastEvent.toRuleCacheEvictionEvent(groupId, FLAPPING_RULE));
        }
    }

    @Override
    public List<SilenceRuleConfig> getSilenceRule(Long groupId) {
        return getSilenceRulesCache().get(groupId);
    }

    @Override
    public void invalidSilenceRuleCache(long groupId, boolean broadcast) {
        this.getSilenceRulesCache().invalidate(groupId);
        if (broadcast) {
            broadcastCacheEvictionEvent(EvictL1RuleCacheBroadcastEvent.toRuleCacheEvictionEvent(groupId, SILENCE_RULE));
        }
    }

    @Override
    public void invalidInhibitRuleCache(long groupId, boolean broadcast) {
        this.getInhibitRulesCache().invalidate(groupId);
        if (broadcast) {
            broadcastCacheEvictionEvent(EvictL1RuleCacheBroadcastEvent.toRuleCacheEvictionEvent(groupId, INHIBIT_RULE));
        }
    }

    @Override
    public List<InhibitRuleConfig> getInhibitRules(Long groupId) {
        return getInhibitRulesCache().get(groupId);
    }

    @Override
    public void storeIncident(ActiveIncident incident) {
        final long group = incident.getGroupId();
        final String iid = incident.getIncidentId();

        // value maybe empty string
        Map<String, String> attrKVs =  extractValues(incident, asList(SELECTABLE_ATTRS));
        Map<String, String> labelKVs = incident.getLabels();

        // 1. save incident detail
        RMap<String, ActiveIncident> aiMap = redisson.getMap(INCIDENT_INFO.format(group + ""), JsonJacksonCodec.INSTANCE);
        aiMap.put(iid, incident);

        try {
            getIncidentInfoCache(group).put(iid, incident);
        } catch (Exception e) {
            log.warn("refresh local incidentInfoCache on store failed, gid={}, iid={}, err={}", group, iid, e.getMessage());
        }

        // 2. store triggered time series
        long startSec = incident.getStartTime() <= 0 ? Instant.now().getEpochSecond() : incident.getStartTime();
        this.storeTriggeredTimeSeries(group, incident.getHash(), iid, startSec);

        // 2.1 组粒度活跃故障 "最近触发时间" zset 索引, 供 LabelSelector 按最近匹配裁剪
        storeRecentIndex(group, iid, startSec);

        // 3. save active incident by attr index
        attrKVs.forEach((k, v) -> {
            if (isNotBlank(v)) {
                String hv = doCompress(v.trim());
                redisson.getSetMultimap(ACTIVE_INCIDENT_BY_ATTR.format(group + "", k)).put(hv, iid);
                invalidateLabelSelectorIndexCache(group, k, hv);
            }
        });

        // 4. save active incident by label index
        if (labelKVs != null) {
            labelKVs.forEach((k, v) -> {
                if (!IGNORE_CACHE_LABEL_KEYS.contains(k) && isNotBlank(v)) {
                    String hv = doCompress(v.trim());
                    redisson.getSetMultimap(ACTIVE_INCIDENT_BY_LABEL.format(group + "", k)).put(hv, iid);
                    invalidateLabelSelectorIndexCache(group, k, hv);
                }
            });
        }
    }

    @Override
    public void removeIncident(ActiveIncident incident) {
        final long gid = incident.getGroupId();
        final String iid = incident.getIncidentId();

        try {
            getIncidentInfoCache(gid).invalidate(iid);
            removeRecentIndex(gid, iid);
        } catch (Exception e) {
            log.warn("invalidate local incidentInfoCache on remove failed, gid={}, iid={}, err={}", gid, iid, e.getMessage());
        }

        // 基础信息缓存
        RMap<String, ActiveIncident> aiMap = redisson.getMap(INCIDENT_INFO.format(gid + ""), JsonJacksonCodec.INSTANCE);
        aiMap.remove(iid);

        // clear merged alert hashes
        RSet<String> alertHashes = redisson.getSet(INCIDENT_HASHES.format(iid), StringCodec.INSTANCE);
        alertHashes.expire(Duration.ofMinutes(5));

        Map<String, String> attrKVs =  extractValues(incident, asList(ActiveIncident.SELECTABLE_ATTRS));
        Map<String, String> labelKVs = incident.getLabels();

        // invalidate index cache by label & attr
        attrKVs.forEach((k, v) -> {
            if (StringUtils.isBlank(v.trim())) {
                return;
            }
            String hv = doCompress(v.trim());
            redisson.getSetMultimap(ACTIVE_INCIDENT_BY_ATTR.format(gid + "", k)).remove(hv, iid);
            invalidateLabelSelectorIndexCache(gid, k, hv);
        });

        if (labelKVs != null) {
            labelKVs.forEach((k, v) -> {
                if (StringUtils.isBlank(v.trim())) {
                    return;
                }
                String hv = doCompress(v.trim());
                redisson.getSetMultimap(ACTIVE_INCIDENT_BY_LABEL.format(gid + "", k)).remove(hv, iid);
                invalidateLabelSelectorIndexCache(gid, k, hv);
            });
        }
    }

    /**
     * 失效本地缓存
     */
    private void invalidateLabelSelectorIndexCache(long gid, String k, String v) {
        if (isBlank(k) || isBlank(v)) {
            return;
        }
        LoadingCache<Tuple2<String, String>, Set<String>> indexCacheL1 =
                k.startsWith("labels.") ? getLabelIndexCache(gid) : getAttrIndexCache(gid);
        indexCacheL1.invalidate(Tuples.of(k, v));

        // TODO 未广播失效, lazy expire
    }

    @Override
    public void updateIncidentStat(ActiveIncident incident) {
        checkNotNull(incident);
        checkArgument(incident.getGroupId() > 0, "groupId is invalid");
        checkNotNull(incident.getIncidentId());

        RMap<String, ActiveIncident> aiMap = redisson.getMap(INCIDENT_INFO.format(incident.getGroupId() + ""), JsonJacksonCodec.INSTANCE);
        aiMap.put(incident.getIncidentId(), incident);

        try {
            getIncidentInfoCache(incident.getGroupId()).put(incident.getIncidentId(), incident);

            long score = incident.getLastTime() > 0 ? incident.getLastTime()
                    : (incident.getStartTime() > 0 ? incident.getStartTime() : Instant.now().getEpochSecond());
            storeRecentIndex(incident.getGroupId(), incident.getIncidentId(), score);
        } catch (Exception e) {
            log.warn("refresh local incidentInfoCache on update failed, gid={}, iid={}, err={}",
                    incident.getGroupId(), incident.getIncidentId(), e.getMessage());
        }
    }

    @Override
    public Set<String> loadAttrValues(Long groupId, String key) {
        String cacheKey = ACTIVE_INCIDENT_BY_ATTR.format(groupId + "", key);
        RSetMultimap<String, String> map = redisson.getSetMultimap(cacheKey);
        return Sets.newHashSet(map.values());

//        Map<String, ActiveIncident> result = new HashMap<>();
//        RBatch batch = redisson.createBatch(BatchOptions.defaults());
//        for (String key : keys) {
//            batch.getSetMultimap(ACTIVE_INCIDENT_BY_ATTR.format(groupId + "", key), JsonJacksonCodec.INSTANCE).;
//            batch.getBucket(ACTIVE_INCIDENT_INFO.format(id), JsonJacksonCodec.INSTANCE).getAsync();
//        }
//        List<?> list = batch.execute().getResponses();
//        for (int i = 0; i < list.size(); i++) {
//            ActiveIncident incident = (ActiveIncident) list.get(i);
//            result.put(incident.getIncidentId(), incident);
//        }
//        return result;
    }

    @Override
    public Set<String> loadLabelValues(Long groupId, String key) {
        if (key.startsWith("labels.") && key.length() > 7) {
            key = key.substring(7).trim();
        }
        String cacheKey = ACTIVE_INCIDENT_BY_LABEL.format(groupId + "", key);
        RSetMultimap<String, String> map = redisson.getSetMultimap(cacheKey);

        return Sets.newHashSet(map.values());
    }

    @Override
    public Set<String> findIncidentByAttr(Long groupId, String attrKey, String attrValue) {
        if (isBlank(attrValue)) {
            return Collections.emptySet();
        }
        return getAttrIndexCache(groupId).get(Tuples.of(attrKey, doCompress(attrValue.trim())));
    }

    @Override
    public Set<String> findIncidentByLabel(Long groupId, String labelKey, String labelValue) {
        if (isBlank(labelValue)) {
            return Collections.emptySet();
        }
        if (labelKey.startsWith("labels.") && labelKey.length() > 7) {
            labelKey = labelKey.substring(7).trim();
        }
        if (isBlank(labelKey)) {
            return Collections.emptySet();
        }
        return getLabelIndexCache(groupId).get(Tuples.of(labelKey, doCompress(labelValue.trim())));
    }

    @Override
    public ActiveIncident getIncidentCacheInfo(Long groupId, String iid) {
        return getIncidentInfoCache(groupId).get(iid);
    }

    @Override
    public Map<String, ActiveIncident> getIncidentCacheInfos(Long groupId, Set<String> ids) {
        if (CollectionUtils.isEmpty(ids)) {
            return Collections.emptyMap();
        }
        RMap<String, ActiveIncident> aiMap = redisson.getMap(
                INCIDENT_INFO.format(groupId + ""), JsonJacksonCodec.INSTANCE);
        return aiMap.getAll(ids);
    }


    public Set<String> listHashesOfIncident(String iid) {
        RSet<String> hashSet = redisson.getSet(INCIDENT_HASHES.format(iid), StringCodec.INSTANCE);
        return hashSet.readAll();
    }

    @Override
    public boolean mergeAlertToIncident(String iid, String hash) {
        // 记录关联告警 hash 值, 告警恢复时移除
        RSet<String> hashSet = redisson.getSet(INCIDENT_HASHES.format(iid), StringCodec.INSTANCE);
        return hashSet.add(hash);
    }

    @Override
    public boolean removeAlertFromIncident(String iid, String hash) {
        RSet<String> hashSet = redisson.getSet(INCIDENT_HASHES.format(iid), StringCodec.INSTANCE);
        return hashSet.remove(hash);
    }

    @Override
    public int countTriggeringAlerts(String iid) {
        RSet<String> hashSet = redisson.getSet(INCIDENT_HASHES.format(iid), StringCodec.INSTANCE);
        int size = hashSet.size();
        if (size == 0) {
            hashSet.expire(Duration.ofMinutes(1));
        }
        return size;
    }

    private String doCompress(String payload) {
        checkArgument(StringUtils.isNotBlank(payload), "payload can not be null");
        String md5 = DigestUtils.md5Hex(payload);

        String sha256 = "";
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] bytes = md.digest(payload.getBytes());
            sha256 = Hex.encodeHexString(bytes);
        } catch (NoSuchAlgorithmException e) {
            log.error("Failed compute hash use SHA-256", e);
        }
        return DigestUtils.md5Hex(md5 + sha256);
    }

    /**
     * 相同指纹故障触发时序存储
     */
    private void storeTriggeredTimeSeries(long gid, String hash, String iid, long triggeredTime) {
        RTimeSeries<String, String> ts = redisson.getTimeSeries(
                INCIDENT_TRIGGERED_TIME_SERIES.format(gid + "", hash), StringCodec.INSTANCE);
        ts.add(triggeredTime, iid, 1440, TimeUnit.MINUTES);
        ts.expireAsync(Duration.ofHours(24));
    }

    /**
     * 维护最近触发时间索引: score 越大表示越新, 无法复用 INCIDENT_TRIGGERED_TIME_SERIES
     */
    private void storeRecentIndex(long gid, String iid, long scoreSec) {
        try {
            RScoredSortedSet<String> fresh_zSet = redisson.getScoredSortedSet(
                    ACTIVE_INCIDENT_RECENT.format(gid + ""), StringCodec.INSTANCE);
            fresh_zSet.addAsync((double) scoreSec, iid);
        } catch (Exception e) {
            log.warn("storeRecentIndex failed, gid={}, iid={}, score={}, err={}", gid, iid, scoreSec, e.getMessage());
        }
    }

    /**
     * 故障关闭时移除 "组粒度最近触发时间" zset 索引条目。
     */
    private void removeRecentIndex(long gid, String iid) {
        try {
            RScoredSortedSet<String> fresh_zSet = redisson.getScoredSortedSet(
                    ACTIVE_INCIDENT_RECENT.format(gid + ""), StringCodec.INSTANCE);
            fresh_zSet.removeAsync(iid);
        } catch (Exception e) {
            log.warn("Remove Incident RecentIndex failed, gid={}, iid={}, err={}", gid, iid, e.getMessage());
        }
    }

    @Override
    public Set<String> pickRecentIncidentIds(Long groupId, Set<String> candidateIds, int limit) {
        if (CollectionUtils.isEmpty(candidateIds)) {
            return Collections.emptySet();
        }

        if (limit <= 0 || candidateIds.size() <= limit) {
            return candidateIds;
        }

        Set<String> picked = new LinkedHashSet<>(limit);
        try {
            RScoredSortedSet<String> fresh_zSet = redisson.getScoredSortedSet(
                    ACTIVE_INCIDENT_RECENT.format(groupId + ""), StringCodec.INSTANCE);

            final int fzss = fresh_zSet.size();
            if (fzss <= 0) {
                // 历史数据或故障写入未覆盖, 回退: 直接从候选集截取 limit 条, 这里不保证顺序, 但避免一次性反序列化大集合
                Iterator<String> it = candidateIds.iterator();
                while (picked.size() < limit && it.hasNext()) {
                    picked.add(it.next());
                }
                return picked;
            }

            final int batch = Math.min(limit - 1, 200);
            int start = 0;
            while (start < fzss && picked.size() < limit) {
                int end = Math.min(start + batch - 1, fzss - 1);
                Collection<String> slice = fresh_zSet.valueRangeReversed(start, end);
                if (slice == null || slice.isEmpty()) {
                    break;
                }
                for (String iid : slice) {
                    if (candidateIds.contains(iid)) {
                        picked.add(iid);
                        if (picked.size() >= limit) {
                            break;
                        }
                    }
                }
                start += batch;
            }
        } catch (Exception e) {
            log.warn("PickRecentIncidentIds failed, groupId={}, candidateSize={}, limit={}, err={}",
                    groupId, candidateIds.size(), limit, e.getMessage());
            // fallback: 直接截取候选集
            picked.clear();
            Iterator<String> it = candidateIds.iterator();
            while (picked.size() < limit && it.hasNext()) {
                picked.add(it.next());
            }
        }

        return picked;
    }

    /**
     * 统计时间范围内故障触发次数 (相同故障指纹认为是相同故障)
     */
    @Override
    public int countTriggeredTimesByRange(long gid, String hash, long start, long end, int limit) {
        RTimeSeries<String, String> ts = redisson.getTimeSeries(
                INCIDENT_TRIGGERED_TIME_SERIES.format(gid + "", hash), StringCodec.INSTANCE);
        return ts.range(start, end, limit).size();
    }

    @Override
    public String lastIncidentIdOfHash(long gid, String hash) {
        RTimeSeries<String, String> ts = redisson.getTimeSeries(
                INCIDENT_TRIGGERED_TIME_SERIES.format(gid + "", hash), StringCodec.INSTANCE);
        return ts.last();
    }

    @Override
    public IncidentControlState getIncControlState(long gid, String hash) {
        RMap<String, IncidentControlState> aiMap = redisson.getMap(INCIDENT_CONTROL_STATES.format(gid + ""), JsonJacksonCodec.INSTANCE);
        return aiMap.getOrDefault(hash, IncidentControlState.defaultState());
    }

    @Override
    public void flappingBefore(long gid, String hash, long timestamp) {
        IncidentControlState state = getIncControlState(gid, hash);
        if (timestamp > state.getFlappingBefore()) {
            state.setFlappingBefore(timestamp);
        }
        RMap<String, IncidentControlState> aiMap = redisson.getMap(INCIDENT_CONTROL_STATES.format(gid + ""), JsonJacksonCodec.INSTANCE);
        aiMap.put(hash, state);
    }

    @Override
    public void snoozedBefore(long gid, String iid, long timestamp) {
//        IncidentControlState state = getIncControlState(gid, hash);
//        if (timestamp > state.getSnoozedBefore()) {
//            state.setSnoozedBefore(timestamp);
//        }
//        RMap<String, IncidentControlState> aiMap = redisson.getMap(INCIDENT_CONTROL_STATES.format(gid + ""), JsonJacksonCodec.INSTANCE);
//        aiMap.put(hash, state);
        // TODO 直接更新故障状态

        ActiveIncident inc = this.getIncidentCacheInfo(gid, iid);
        if (inc == null) {
            throw new IllegalStateException();
        }
        long maxUntil = Instant.now().plusSeconds(86400).getEpochSecond();
        if (timestamp > 0 && timestamp <= maxUntil) {
            inc.setSnoozedBefore(maxUntil);
        }
        this.updateIncidentStat(inc);
    }

    //-- Delay Message Scan --//
    public <X> RDelayedQueue<X> getRDelayedQ(String key) {
        return redisson.getDelayedQueue(getRBlockingQ(key));
    }

    public <X> RBlockingQueue<X> getRBlockingQ(String key) {
        return redisson.getBlockingQueue(key, JsonJacksonCodec.INSTANCE);
    }


}
