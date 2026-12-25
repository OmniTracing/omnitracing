package io.omnitracing.alerthub.common.bo.resp;

import lombok.Data;

/**
 * @create 2024/2/26 15:35
 * @description 饼状图统计数据
 */
@Data
public class PieChartRespBO extends AbstractChartDataRespBO{

    /**
     * 指标名称
     */
    private String name;

    /**
     * 数值
     */
    private String value;
}
