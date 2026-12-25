package io.omnitracing.alerthub.web.controller.req;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.io.Serializable;
import java.util.Date;
import java.util.List;

/**
 * 添加值班排班请求
 * @create 2024/9/5 15:01
 */
@Data
public class DutyScheduleRuleAddReq implements Serializable {

    /**
     * id，新增为空，更新需要带上
     */
    private Long id;

    /**
     * 业务组ID
     */
    private Long groupId;

    /**
     * 值班ID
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

