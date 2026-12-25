package io.omnitracing.alerthub.common.bo.resp;

import lombok.Data;

/**
 * @create 2024/5/6 16:27
 * @description 告警数和降噪比对比统计图对象
 */
@Data
public class AlertCountDeNoiseChartRespBO extends AbstractChartDataRespBO{

    /**
     * 故障统计日期
     */
    private String time;

    /**
     * 真实告警出来的数量
     */
    private Integer alertCount;

    /**
     * 事件数量
     */
    private Integer eventCount;
}
