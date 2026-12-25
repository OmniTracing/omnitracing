package io.omnitracing.alerthub.repository.domain;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;

/**
 * 告警收敛配置
 */
@TableName("hub_alert_flapping_rule")
public class FlappingRulePO extends BaseEntity {

    // 所属业务组 id
    private long groupId;

    // 进入抖动状态窗口
    @TableField("in_mins")
    private long inMinutes;

    // 进入抖动状态阈值
    @TableField("max_changes")
    private long maxChanges;

    // 收敛窗口大小
    @TableField("mute_mins")
    private long muteMinutes;

    public long getGroupId() {
        return groupId;
    }

    public void setGroupId(long groupId) {
        this.groupId = groupId;
    }

    public long getInMinutes() {
        return inMinutes;
    }

    public void setInMinutes(long inMinutes) {
        this.inMinutes = inMinutes;
    }

    public long getMaxChanges() {
        return maxChanges;
    }

    public void setMaxChanges(long maxChanges) {
        this.maxChanges = maxChanges;
    }

    public long getMuteMinutes() {
        return muteMinutes;
    }

    public void setMuteMinutes(long muteMinutes) {
        this.muteMinutes = muteMinutes;
    }
}
