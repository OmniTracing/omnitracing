package io.omnitracing.alerthub.cache;

import io.omnitracing.alerthub.cache.object.*;
import org.redisson.api.RBlockingQueue;
import org.redisson.api.RDelayedQueue;

import java.util.List;
import java.util.Map;
import java.util.Set;

public interface CacheManager {
    /**
     * 获取业务组聚合规则配置
     */
    GroupRuleConfig getGroupRule(Long groupId);

    /**
     * 过期告警聚合规则 L1 Cache
     */
    void invalidGroupRuleCache(long groupId, boolean broadcast);

    /**
     * 获取故障收敛规则配置
     */
    FlappingRuleConfig getFlappingRule(Long groupId);

    /**
     * 过期告警收敛规则 L1 Cache
     */
    void invalidFlappingRuleCache(long groupId, boolean broadcast);

    /**
     * 获取静默规则列表 (有序)
     */
    List<SilenceRuleConfig> getSilenceRule(Long groupId);


    void invalidSilenceRuleCache(long groupId, boolean broadcast);

    /**
     * 获取抑制规则列表 (有序)
     */
    List<InhibitRuleConfig> getInhibitRules(Long groupId);

    /**
     * 过期告警抑制规则 L1 Cache
     */
    void invalidInhibitRuleCache(long groupId, boolean broadcast);

    /**
     * 故障触发: 记录活跃故障缓存
     */
    void storeIncident(ActiveIncident incident);

    /**
     * 故障恢复: 清理LabelSelector一二级缓存, 以及活跃故障缓存
     */
    void removeIncident(ActiveIncident incident);

    /**
     * 活跃故障状态更新, 如告警合并计入告警合并数量, 最后触发时间等
     */
    void updateIncidentStat(ActiveIncident incident);

    /**
     * 提取attr key下所有活动故障 ID
     * @return active incident ids
     */
    Set<String> loadAttrValues(Long groupId, String key);

    /**
     * 提取label key下所有活动故障 ID
     * @return active incident ids
     */
    Set<String> loadLabelValues(Long groupId, String key);

    Set<String> findIncidentByAttr(Long groupId, String attrKey, String attrValue);

    Set<String> findIncidentByLabel(Long groupId, String labelKey, String labelValue);

    ActiveIncident getIncidentCacheInfo(Long groupId, String iid);

//    Map<String, ActiveIncident> getIncidentCacheInfos(Long groupId, String... ids);
    Map<String, ActiveIncident> getIncidentCacheInfos(Long groupId, Set<String> ids);

    /**
     * 按"最近触发时间"倒序从候选 id 中挑选最新的 limit 条。
     *
     *  @param groupId      业务组 id
     * @param candidateIds 候选 id 集合
     * @param limit        最多返回条数, 为 0 时返回候选全集
     */
    Set<String> pickRecentIncidentIds(Long groupId, Set<String> candidateIds, int limit);

    /**
     * 获取故障关联告警指纹清单
     */
    Set<String> listHashesOfIncident(String iid);

    /**
     * 合并告警至故障: 更新故障关联告警指纹缓存
     */
    boolean mergeAlertToIncident(String iid, String hash);

    /**
     * 告警恢复: 从故障中移除对应的告警指纹, 如果故障中不再包含告警指纹, 则故障恢复
     */
    boolean removeAlertFromIncident(String iid, String hash);

    /**
     * 获取故障关联告警指纹数量(去重)
     */
    int countTriggeringAlerts(String iid);

    /**
     * 统计时间范围内故障触发次数 (相同故障指纹认为是相同故障)
     * @param limit max 100
     */
    int countTriggeredTimesByRange(long gid, String hash, long start, long end, int limit);

    /**
     * 根据故障指纹提取最近一次触发的故障 id
     */
    String lastIncidentIdOfHash(long gid, String hash);

    /**
     * 故障指纹维护获取当前控制状态: 抖动 / 暂时屏蔽
     */
    IncidentControlState getIncControlState(long gid, String hash);

    /**
     * 截止 xxx 之前不再发送通知
     * @param timestamp 秒时间戳
     */
    void flappingBefore(long gid, String hash, long timestamp);

    /**
     * 截止 xxx 之前屏蔽故障, 用户行为, 短期屏蔽
     * @param timestamp 秒时间戳
     */
    void snoozedBefore(long gid, String iid, long timestamp);

    <X> RDelayedQueue<X> getRDelayedQ(String key);

    <X> RBlockingQueue<X> getRBlockingQ(String key);

}
