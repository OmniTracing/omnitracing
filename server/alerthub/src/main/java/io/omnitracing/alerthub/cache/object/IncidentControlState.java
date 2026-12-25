package io.omnitracing.alerthub.cache.object;

public class IncidentControlState {

    // 收敛截止时间, 秒时间戳
    private long flappingBefore;
    // 屏蔽截止时间, 秒时间戳
    private long snoozedBefore;

    public static IncidentControlState defaultState() {
        return new IncidentControlState();
    }

    public long getFlappingBefore() {
        return flappingBefore;
    }

    public void setFlappingBefore(long flappingBefore) {
        this.flappingBefore = flappingBefore;
    }

    public long getSnoozedBefore() {
        return snoozedBefore;
    }

    public void setSnoozedBefore(long snoozedBefore) {
        this.snoozedBefore = snoozedBefore;
    }
}
