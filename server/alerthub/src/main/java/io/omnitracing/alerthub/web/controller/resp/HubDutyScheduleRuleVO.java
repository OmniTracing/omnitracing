package io.omnitracing.alerthub.web.controller.resp;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.util.Date;
import java.util.List;

/**
 * @create 2024/9/5 19:22
 */
@Data
public class HubDutyScheduleRuleVO {


    /**
     * id
     */
    private Long id;

    /**
     * 业务组ID
     */
    private Long groupId;

    /**
     * 关联值班配置ID
     */
    private Long scheduleId;

    /**
     * 名称
     */
    private String name;

    /**
     * 值班人员列表
     */
    private List<Long> userIds;

    /**
     * 值班人员列表
     */
    private List<UserVO> users;

    /**
     * 开始时间
     */
    @JsonFormat(locale = "zh", timezone = "GMT+8", pattern = "yyyy-MM-dd HH:mm")
    private Date startTime;

    /**
     * 结束时间
     */
    @JsonFormat(locale = "zh", timezone = "GMT+8", pattern = "yyyy-MM-dd HH:mm")
    private Date endTime;

}
