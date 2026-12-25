package io.omnitracing.alerthub.repository.domain;

import com.baomidou.mybatisplus.annotation.TableName;

/**
 * 告警抑制规则
 */
@TableName("hub_alert_inhibit_rule")
public class InhibitRulePO extends BaseEntity {

    // 归属业务组 id
    private Long groupId;

    // 规则名称
    private String ruleName;

    // 规则描述
    private String description;

    // 生效优先级
    private int status;

    // 新故障过滤规则
    private String sourceFilter;

    // 活跃故障过滤规则
    private String targetFilter;

    // 新故障与活跃故障匹配维度
    private String equals;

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

    public int getStatus() {
        return status;
    }

    public void setStatus(int status) {
        this.status = status;
    }

    public String getSourceFilter() {
        return sourceFilter;
    }

    public void setSourceFilter(String sourceFilter) {
        this.sourceFilter = sourceFilter;
    }

    public String getTargetFilter() {
        return targetFilter;
    }

    public void setTargetFilter(String targetFilter) {
        this.targetFilter = targetFilter;
    }

    public String getEquals() {
        return equals;
    }

    public void setEquals(String equals) {
        this.equals = equals;
    }
}
