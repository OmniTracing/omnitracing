package io.omnitracing.alerthub.repository.domain;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import io.omnitracing.alerthub.common.enums.ConfigStatusEnum;
import io.omnitracing.alerthub.web.controller.resp.HubDutyScheduleVO;
import lombok.Data;
import org.springframework.beans.BeanUtils;

/**
 * 值班表
 * @TableName hub_duty_schedule
 */
@TableName(value ="hub_duty_schedule")
@Data
public class HubDutySchedulePO extends BaseEntity {

    /**
     * 业务组ID
     */
    private Long groupId;

    /**
     * 名称
     */
    private String name;

    /**
     * 状态
     * @see ConfigStatusEnum#getCode()
     */
    private String status;

    @TableField(exist = false)
    private static final long serialVersionUID = 1L;

    public HubDutyScheduleVO model2vo(){
        HubDutyScheduleVO vo = new HubDutyScheduleVO();
        BeanUtils.copyProperties(this, vo);
        return vo;
    }
}
