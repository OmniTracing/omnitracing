package io.omnitracing.alerthub.cache.object;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * {
 *   "group_id": 2255865966189,
 *   "rule_name": "静默规则1",
 *   "description": "abcd",
 *   "filters": [
 *     [
 *       {
 *         "oper": "IN",
 *         "key": "severity",
 *         "vals": [
 *           "Critical",
 *           "Warning",
 *           "Info"
 *         ]
 *       }
 *     ]
 *   ],
 *   "time_filter": {
 *     "start_time": 1701689139,
 *     "end_time": 1702633004
 *   }
 * }
 */
public class SilenceRuleConfig {

    public static final int SINGLE_MODE = 0;
    public static final int PERIOD_MODE = 1;

    public static final int ENABLE_STATUS = 1;
    public static final int DISABLED_STATUS = 0;

    private Long id;
    private Long groupId;

    private String ruleName;
    private String description;

    private List<MatchCondition[]> filters;

    // 0: 单次静默 1: 周期静默
    private int mode;
    private int status;

    // 单次静默配置 (秒时间戳): 与periodWindow互斥
    private long startTime;
    private long endTime;

    // 周期静默配置: 与startTime/endTime互斥
    private List<PeriodWindow> periodWindow = new ArrayList<>();

    private long lastUpdateTime;
    private String lastUpdateUser;

    public boolean isEffective() {
        return isEffective(Instant.now().getEpochSecond());
    }

    /**
     * 判断当前是否在生效窗口期
     * @param timestamp 秒时间戳
     */
    public boolean isEffective(long timestamp) {
        if (status != ENABLE_STATUS) {
            return false;
        }
        // 根据系统当前时间判断是否生效
        switch (this.mode)
        {
            case SINGLE_MODE:
                return timestamp >= startTime && timestamp <= endTime;
            case PERIOD_MODE:
                for (PeriodWindow window : periodWindow) {
                    if (window.isEffective(timestamp)) {
                        return true;
                    }
                }
                return false;
            default:
                return false;
        }
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getGroupId() {
        return groupId;
    }

    public void setGroupId(Long groupId) {
        this.groupId = groupId;
    }

    public String getRuleName() {
        return ruleName;
    }

    public void setRuleName(String ruleName) {
        this.ruleName = ruleName;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public List<MatchCondition[]> getFilters() {
        return filters;
    }

    public void setFilters(List<MatchCondition[]> filters) {
        this.filters = filters;
    }

    public int getMode() {
        return mode;
    }

    public void setMode(int mode) {
        this.mode = mode;
    }

    public int getStatus() {
        return status;
    }

    public void setStatus(int status) {
        this.status = status;
    }

    public long getStartTime() {
        return startTime;
    }

    public void setStartTime(long startTime) {
        this.startTime = startTime;
    }

    public long getEndTime() {
        return endTime;
    }

    public void setEndTime(long endTime) {
        this.endTime = endTime;
    }

    public List<PeriodWindow> getPeriodWindow() {
        return periodWindow;
    }

    public void setPeriodWindow(List<PeriodWindow> periodWindow) {
        this.periodWindow = periodWindow;
    }

    public long getLastUpdateTime() {
        return lastUpdateTime;
    }

    public void setLastUpdateTime(long lastUpdateTime) {
        this.lastUpdateTime = lastUpdateTime;
    }

    public String getLastUpdateUser() {
        return lastUpdateUser;
    }

    public void setLastUpdateUser(String lastUpdateUser) {
        this.lastUpdateUser = lastUpdateUser;
    }
}
