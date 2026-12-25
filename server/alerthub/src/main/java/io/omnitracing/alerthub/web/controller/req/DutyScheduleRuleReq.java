package io.omnitracing.alerthub.web.controller.req;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.util.Date;

/**
 * 值班请求
 * @create 2024/9/5 19:47
 */
@Data
public class DutyScheduleRuleReq {

    /**
     * 业务组ID
     */
    private Long groupId;

    /**
     * 值班ID
     */
    private Long scheduleId;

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
