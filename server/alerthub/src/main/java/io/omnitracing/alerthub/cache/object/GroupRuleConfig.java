package io.omnitracing.alerthub.cache.object;

import java.util.ArrayList;
import java.util.List;

import static java.lang.Math.max;
import static java.lang.Math.min;

/**
 * 告警聚合规则缓存对象
 * {
 *   "groupId": 2255865966189,
 *   "group": {				// 分组聚合配置, 根据配置解析返回 true / false
 *     "mode": "r",			// 聚合模式: n (不聚合); r (规则聚合);
 *     "equals": [
 *       [
 *         "title"
 *       ],
 *       [
 *         "labels.check",
 *         "labels.resource"
 *       ]
 *     ],
 *     "time_window": 5,		// 聚合窗口 (min), 0 表示不聚合, max=60min
 *     "storm_threshold": 10	// 风暴预警 (告警次数), 0 表示不开启, max=10000
 *   }
 * }
 */
public class GroupRuleConfig {

    public static final GroupRuleConfig DEFAULT = new GroupRuleConfig();

    public static final int MAX_MINUTES_TIME_WINDOW = 60;
    public static final int MAX_STORM_THRESHOLD = 10000;

    static {
        DEFAULT.setMode("n");
        DEFAULT.setEquals(new ArrayList<>(0));
        DEFAULT.setTimeWindow(0);
        DEFAULT.setStormThreshold(0);
    }

    private long id;

    private long groupId;

    // n / r / i
    private String mode = "n";

    // 第一层 or 第二层 and
    private List<String[]> equals = new ArrayList<>(0);

    // max = 60
    private long timeWindow;

    // max = 10000
    private long stormThreshold;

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

    public String getMode() {
        return mode;
    }

    public void setMode(String mode) {
        this.mode = mode;
    }

    public List<String[]> getEquals() {
        return equals;
    }

    public void setEquals(List<String[]> equals) {
        this.equals = equals;
    }

    public long getTimeWindow() {
        return max(timeWindow, 0);
    }

    public void setTimeWindow(long timeWindow) {
        this.timeWindow = min(max(timeWindow, 0), MAX_MINUTES_TIME_WINDOW);
    }

    public long getStormThreshold() {
        return max(stormThreshold, 0);
    }

    public void setStormThreshold(long stormThreshold) {
        this.stormThreshold = min(max(stormThreshold, 0), MAX_STORM_THRESHOLD);
    }
}
