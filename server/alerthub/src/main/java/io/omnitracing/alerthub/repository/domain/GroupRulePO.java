package io.omnitracing.alerthub.repository.domain;

import com.baomidou.mybatisplus.annotation.TableName;

/**
 * 告警聚合规则PO
 */

@TableName(value ="hub_alert_group_rule")
public class GroupRulePO extends BaseEntity {

    // 所属业务组 id
    private Long groupId;

    // 聚合模式 (n: 不聚合, r: 规则聚合, i: 智能聚合)
    private String mode;

    // 匹配模式 (仅当规则聚合模式时生效)
    private String equals;

    // 聚合窗口
    private long timeWindow = 0;

    // 风暴预警阈值
    private long stormThreshold = 0;

    public Long getGroupId() {
        return groupId;
    }

    public void setGroupId(Long groupId) {
        this.groupId = groupId;
    }

    public String getMode() {
        return mode;
    }

    public void setMode(String mode) {
        this.mode = mode;
    }

    public String getEquals() {
        return equals;
    }

    public void setEquals(String equals) {
        this.equals = equals;
    }

    public long getTimeWindow() {
        return timeWindow;
    }

    public void setTimeWindow(long timeWindow) {
        this.timeWindow = timeWindow;
    }

    public long getStormThreshold() {
        return stormThreshold;
    }

    public void setStormThreshold(long stormThreshold) {
        this.stormThreshold = stormThreshold;
    }
}
