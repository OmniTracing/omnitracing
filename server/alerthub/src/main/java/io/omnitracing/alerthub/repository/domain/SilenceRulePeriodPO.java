package io.omnitracing.alerthub.repository.domain;

import com.baomidou.mybatisplus.annotation.TableName;

/**
 * 告警静默重复周期配置
 */
@TableName("hub_alert_silence_rule_period")
public class SilenceRulePeriodPO extends BaseEntity {

    // 所属静默规则id
    private Long timeFilterId;

    // 重复星期 1-7
    private String repeatWeekday;

    // 重复开始时间, 分钟粒度, 00:00
    private String start;

    // 重复结束时间, 分钟粒度, 23:59
    private String end;

    public Long getTimeFilterId() {
        return timeFilterId;
    }

    public void setTimeFilterId(Long timeFilterId) {
        this.timeFilterId = timeFilterId;
    }

    public String getRepeatWeekday() {
        return repeatWeekday;
    }

    public void setRepeatWeekday(String repeatWeekday) {
        this.repeatWeekday = repeatWeekday;
    }

    public String getStart() {
        return start;
    }

    public void setStart(String start) {
        this.start = start;
    }

    public String getEnd() {
        return end;
    }

    public void setEnd(String end) {
        this.end = end;
    }
}
