package io.omnitracing.alerthub.common.bo.resp;

import lombok.Data;

/**
 * @create 2024/2/26 15:36
 * @description 每日告警数柱状图数据
 */
@Data
public class AlertCountChartRespBO extends AbstractChartDataRespBO{

    /**
     * x轴数据
     */
    private String xData;

    /**
     * y轴数据
     */
    private String yData;
}
