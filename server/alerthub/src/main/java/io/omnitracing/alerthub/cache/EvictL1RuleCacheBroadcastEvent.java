package io.omnitracing.alerthub.cache;

import lombok.Data;

import java.time.Instant;

@Data
public class EvictL1RuleCacheBroadcastEvent {

    private long groupId;
    private String ruleType;
    private long timestamp;

    public static EvictL1RuleCacheBroadcastEvent toRuleCacheEvictionEvent(long groupId, String type) {
        EvictL1RuleCacheBroadcastEvent event = new EvictL1RuleCacheBroadcastEvent();
        event.setGroupId(groupId);
        event.setRuleType(type);
        event.setTimestamp(Instant.now().toEpochMilli());
        return event;
    }

}
