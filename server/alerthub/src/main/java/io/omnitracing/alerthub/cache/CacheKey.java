package io.omnitracing.alerthub.cache;

import io.omnitracing.alerthub.util.TemplatedString;

import java.util.Map;

public enum CacheKey {

    //-- 活跃故障(未关闭) 索引, 按group id分区 --//
    /**
     * [groupid]/[attr_key]
     * - field = [attr_value]
     */
    ACTIVE_INCIDENT_BY_ATTR("alerthub:incident:attr_idx/[]/[]"),
    /**
     * [groupid]/[label_key]
     * - field = [label_value]
     */
    ACTIVE_INCIDENT_BY_LABEL("alerthub:incident:label_idx/[]/[]"),

    /**
     * [groupid]
     * - 用于 LabelSelector 按"最近匹配原则"裁剪大候选集: 拿到候选 id 集合后,
     * - 先从该 zSet 按 score 倒序取出与候选集求交的前 N 条 id, 再去拉取详情, 避免一次性反序列化大量历史活跃故障。
     */
    ACTIVE_INCIDENT_RECENT("alerthub:incident:recent/[]"),

    //-- 组粒度活跃故障信息 --//
    /**
     * [groupid]
     * - field = [incident_id]
     */
    INCIDENT_INFO("alerthub:incident:details/[]"),

    //-- 故障关联告警缓存 (指纹去重) --//
    /**
     * Sets
     * [incident_id] - {hash}
     */
    INCIDENT_HASHES("alerthub:incident:hashes_set/[]"),

    // TODO hash_his_incidents  SortedSet Score = trigger time

    /**
     * Sets
     * [hash] - {alert_id}
     */
//    HASH_ALERT_IDS("alerthub:alert_hash:alert_id_set/[]"),

    /**
     * 故障更新锁
     */
    INCIDENT_UPDATE_LOCK("alerthub:lock:incident_update_[]"),

    /**
     * Sets
     * [groupId]/[hash] - {incident_id} & timestamp
     */
    INCIDENT_TRIGGERED_TIME_SERIES("alerthub:incident:time_series/[]/[]"),

    /**
     * 收敛截止时间, 屏蔽截止时间
     * [groupId]
     * - /[hash] - state
     */
    INCIDENT_CONTROL_STATES("alerthub:incident:control_stats/[]"),


    /**
     * 告警降噪配置过期事件
     */
    RULE_CACHE_EVICTION_TOPIC("alerthub:group_rule:cache_eviction"),


    /**
     * 用户信息缓存
     */
    USER_INFO_CACHE("alerthub:userinfo/[]"),

    /**
     * 策略配置缓存
     */
    STRATEGY_CONFIG_CACHE("alerthub:strategy/[]"),

    /**
     * 模版信息缓存
     */
    TEMPLATE_INFO_CACHE("alerthub:template/[]"),

    /**
     * 模版更新锁
     */
    TEMPLATE_UPDATE_LOCK("alerthub:template:update:lock/[]"),

    /**
     * 模版添加锁
     */
    TEMPLATE_ADD_LOCK("alerthub:template:add:lock/[]"),

    /**
     * 用户通知关联缓存
     */
    USER_NOTIFY_RELATION_CACHE("alerthub:user:relation/[]/[]"),

    /**
     * 每个模版使用的次数记录
     */
    TEMPLATE_USE_TIME("alerthub:template:use:times/[]/[]"),

    /**
     * 通知渠道次数限制
     */
    CHANNEL_NOTIFY_LIMIT("alerthub:channel:notify:limit/[]/[]"),

    INCIDENT_AUTO_CLOSE_DELAYED_QUEUE("alerthub:incident:auto_close_DQ"),

    /**
     * 所有http接口缓存
     */
    HTTP_URI_CACHE("alerthub:http:api/[]"),

    /**
     * 所有dubbo接口缓存
     */
    DUBBO_API_CACHE("alerthub:dubbo:api/[]"),
    ;

    private final TemplatedString<Map<String,String>> pattern;
    CacheKey(String pattern) {
        this.pattern = TemplatedString.ofStringMap(pattern, new String[] { "[", "]"});
    }

    public String format(String... args) {
        return pattern.format(args);
    }

}
