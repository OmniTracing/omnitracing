package io.omnitracing.alerthub.web.controller.req;

import lombok.Data;

import java.util.List;

/**
 * @create 2024/1/3 10:34
 * @description
 */
@Data
public class DayOfWeekEditItemVO {

    /**
     * 周几 1-周一，2-周二... 7-周日
     */
    private List<Integer> dayOfWeek;

    /**
     * HH:mm:ss 格式 开始时间
     */
    private String beginTime;

    /**
     * HH:mm:ss 格式 结束时间
     */
    private String endTime;
}
