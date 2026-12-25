package io.omnitracing.alerthub.repository.domain;

import com.baomidou.mybatisplus.annotation.TableName;

/**
 * 告警静默规则
 */
@TableName("hub_alert_silence_rule")
public class SilenceRulePO extends BaseEntity {

    private Long groupId;

    // 规则名称
    private String ruleName;

    // 规则描述
    private String description;

    // 规则
    private String filters;

    // 静默模式, 0: 单次静默, 1: 周期静默
    private int mode;

    // 单次静默时段, 告警时间过滤开始时间, 秒时间戳
    private long startTime;
    // 单次静默时段, 告警时间过滤结束时间, 秒时间戳
    private long endTime;

    // 生效优先级, 越小越靠前 [0-9999]
    @Deprecated
    private int priority;

    // 规则状态 1: 启用 0: 禁用
    private int status;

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

    public String getFilters() {
        return filters;
    }

    public void setFilters(String filters) {
        this.filters = filters;
    }

    public int getMode() {
        return mode;
    }

    public void setMode(int mode) {
        this.mode = mode;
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

    public int getPriority() {
        return priority;
    }

    public void setPriority(int priority) {
        this.priority = priority;
    }

    public int getStatus() {
        return status;
    }

    public void setStatus(int status) {
        this.status = status;
    }
}
