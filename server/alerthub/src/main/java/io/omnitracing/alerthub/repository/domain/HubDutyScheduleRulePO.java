package io.omnitracing.alerthub.repository.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.omnitracing.alerthub.web.controller.resp.HubDutyScheduleRuleVO;
import lombok.Data;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.BeanUtils;

import java.util.Arrays;
import java.util.Date;

/**
 * 值班规则表
 * @TableName hub_duty_schedule_rule
 */
@TableName(value ="hub_duty_schedule_rule")
@Data
public class HubDutyScheduleRulePO extends BaseEntity {
    /**
     * id
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 值班ID
     */
    private Long scheduleId;

    /**
     * 业务组ID
     */
    private Long groupId;

    /**
     * 名称
     */
    private String name;

    /**
     * 值班人员列表
     */
    private String userIds;

    /**
     * 开始时间
     */
    private Date startTime;

    /**
     * 结束时间
     */
    private Date endTime;

    @TableField(exist = false)
    private static final long serialVersionUID = 1L;

    public HubDutyScheduleRuleVO model2vo(){
        HubDutyScheduleRuleVO vo = new HubDutyScheduleRuleVO();
        BeanUtils.copyProperties(this, vo);
        String userIds = this.getUserIds();
        if (StringUtils.isNotBlank(userIds)) {
            vo.setUserIds(Arrays.asList(Arrays.stream(userIds.split(",")).filter(StringUtils::isNotBlank).map(Long::parseLong).toArray(Long[]::new)));
        }
        return vo;
    }
}
