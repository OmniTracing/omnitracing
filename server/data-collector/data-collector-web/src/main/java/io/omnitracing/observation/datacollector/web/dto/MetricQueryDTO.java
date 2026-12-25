package io.omnitracing.observation.datacollector.web.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * @create 2024/12/19 17:45
 */
@Data
public class MetricQueryDTO implements Serializable {

    /**
     * 指标名
     */
    private String metricName;

    /**
     * 开始时间戳
     */
    private Long start;

    /**
     * 结束时间戳
     */
    private Long end;
}
