package io.omnitracing.alerthub.cache.object;

import java.util.List;

/**
 * {
 *   "rule_name": "抑制规则1",
 *   "description": "description",
 *   "order": 0,				// 排序
 *   "target_filters": [		// 新故障匹配规则
 *     [
 *       {
 *         "oper": "IN",
 *         "key": "severity",
 *         "vals": [
 *           "Warning"
 *         ]
 *       }
 *     ]
 *   ],
 *   "source_filters": [		// 活跃故障匹配规则
 *     [
 *       {
 *         "oper": "IN",
 *         "key": "severity",
 *         "vals": [
 *           "Critical"
 *         ]
 *       },
 *       {
 *         "oper": "NOTIN",
 *         "key": "labels.ccc",
 *         "vals": [
 *           "123"
 *         ]
 *       }
 *     ]
 *   ],
 *   "attr": [					// 属性对照配置
 *     "title",
 *     "status"
 *   ],
 *   "labels": [
 *     "bbb"
 *   ],
 *   "equals": [
 *     "title",
 *     "status",
 *     "labels.bbb"
 *   ]
 * }
 */
public class InhibitRuleConfig implements Comparable<InhibitRuleConfig> {

    private long id;

    private long groupId;

    private String ruleName;

    private String description;

    // 启用/禁用
    private int status = 1;

    // 新故障匹配规则
    private List<MatchCondition[]> targetFilters;

    // 活跃故障匹配规则
    private List<MatchCondition[]> sourceFilters;

    // 属性匹配维度
    private String[] equals;

    private long lastUpdateTime;
    private String lastUpdateUser;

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

    public int getStatus() {
        return status;
    }

    public void setStatus(int status) {
        this.status = status;
    }

    public List<MatchCondition[]> getTargetFilters() {
        return targetFilters;
    }

    public void setTargetFilters(List<MatchCondition[]> targetFilters) {
        this.targetFilters = targetFilters;
    }

    public List<MatchCondition[]> getSourceFilters() {
        return sourceFilters;
    }

    public void setSourceFilters(List<MatchCondition[]> sourceFilters) {
        this.sourceFilters = sourceFilters;
    }

    public String[] getEquals() {
        return equals;
    }

    public void setEquals(String[] equals) {
        this.equals = equals;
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

    @Override
    public int compareTo(InhibitRuleConfig o) {
        return this.status - o.getStatus();
    }
}
