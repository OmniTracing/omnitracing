package io.omnitracing.observation.datacollector.web.dto;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serializable;
import java.util.List;

/**
 * @create 2024/12/19 16:53
 */
@Data
@Accessors(chain = true)
public class MetricResultDTO implements Serializable {

    // {"Dimensions":[{"Name":"InstanceId","Value":"cdb-f0ife8mn"}],

    /**
     * 开始时间戳
     */
    private Long start;

    /**
     * 结束时间戳
     */
    private Long end;

    /**
     * 统计周期，单位秒
     */
    private Long period;

    /**
     * 单位
     */
    private String unit;

    /**
     * 指标英文名
     */
    private String metricName;

    /**
     * 指标中文名
     */
    private String metricCname;

    /**
     * 指标值列表
     */
    private List<MetricValue> values;

    /**
     * 指标值
     */
    @Data
    public static class MetricValue implements Serializable {

        /**
         * 时间戳
         */
        private Long timestamps;

        /**
         * 指标值
         */
        private String value;
    }

}
