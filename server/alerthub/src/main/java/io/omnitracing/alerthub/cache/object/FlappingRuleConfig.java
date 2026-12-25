package io.omnitracing.alerthub.cache.object;

import static java.lang.Math.max;
import static java.lang.Math.min;

/**
 * 告警收敛规则配置
 * {
 * 	   "in_mins": 60,
 *     "max_changes": 4,
 *     "mute_mins": 120
 * }
 */
public class FlappingRuleConfig {

    public static final int MAX_MINUTES = 1440;
    public static final int MAX_CHANGES = 100;

    public static final FlappingRuleConfig DEFAULT = new FlappingRuleConfig(60, 4, 120);

    public FlappingRuleConfig() {}

    public FlappingRuleConfig(long inMinutes, long maxChanges, long muteMinutes) {
        this.setInMinutes(inMinutes);
        this.setMaxChanges(maxChanges);
        this.setMuteMinutes(muteMinutes);
    }

    public FlappingRuleConfig(long groupId, long inMinutes, long maxChanges, long muteMinutes) {
        this.groupId = groupId;
        this.inMinutes = inMinutes;
        this.maxChanges = maxChanges;
        this.muteMinutes = muteMinutes;
    }

    private long id;

    private long groupId;

    // 1 ~ 1440
    private long inMinutes;
    // 1 ~ 100
    private long maxChanges;
    // 30 ~ 1440
    private long muteMinutes;

    public long getId() {
        return id;
    }

    public void setId(long id) {
        this.id = id;
    }

    public long getGroupId() {
        return groupId;
    }

    public void setGroupId(long groupId) {
        this.groupId = groupId;
    }

    public long getInMinutes() {
        return max(inMinutes, 1);
    }

    public void setInMinutes(long inMinutes) {
        this.inMinutes = min(max(inMinutes, 1), MAX_MINUTES);
    }

    public long getMaxChanges() {
        return max(maxChanges, 2);
    }

    public void setMaxChanges(long maxChanges) {
        this.maxChanges = min(max(maxChanges, 2), MAX_CHANGES);
    }

    public long getMuteMinutes() {
        return max(muteMinutes, 30);
    }

    public void setMuteMinutes(long muteMinutes) {
        this.muteMinutes = min(max(muteMinutes, 30), MAX_MINUTES);
    }
}
