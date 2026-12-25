package io.omnitracing.alerthub.web.controller.resp;

import io.omnitracing.alerthub.common.enums.ChartEnum;
import lombok.Data;

import java.util.List;

/**
 * @create 2024/2/26 16:13
 * @description 统计图VO
 */
@Data
public class AlertChartRespVO {

    /**
     * 统计图类型
     * @see ChartEnum
     */
    private int chartType;

    /**
     * 统计图渲染数据
     */
    private List dataList;
}
