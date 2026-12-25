package io.omnitracing.alerthub.common.bo.resp;

import io.omnitracing.alerthub.common.enums.ChartEnum;
import lombok.Data;

import java.util.Collections;
import java.util.List;

/**
 * @create 2024/2/26 15:02
 * @description
 */
@Data
public class AlertChartRespBO {

    /**
     * 统计图类型
     * @see ChartEnum
     */
    private int chartType;

    /**
     * 统计图渲染数据
     */
    private List<AbstractChartDataRespBO> dataList;

    public static AlertChartRespBO emptyData(int chartType) {
        AlertChartRespBO alertChartRespBO = new AlertChartRespBO();
        alertChartRespBO.setChartType(chartType);
        alertChartRespBO.setDataList(Collections.emptyList());
        return alertChartRespBO;
    }
}
