package io.omnitracing.observation.datacollector.dto;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serializable;
import java.util.Date;

/**
 * Paas监控数据
 * @create 2025/2/28 14:55
 */
@Data
@Accessors(chain = true)
public class PaasMonitorDataDTO implements Serializable {

    /**
     * 统计周期
     */
    private Long period;

    /**
     * 指标名
     */
    private String metricName;

    /**
     * 开始时间
     */
    private Date startTime;

    /**
     * 结束时间
     */
    private Date endTime;

    /**
     * 单位
     */
    private String unit;

    /**
     * 时间戳数组，表示那些时间点有数据，缺失的时间戳，没有数据点，可以理解为掉点了
     */
    private Long [] timestamps;

    /**
     * 监控值数组，该数组和Timestamps一一对应
     */
    private Float [] values;

    /**
     * 监控值数组，该数组和Timestamps一一对应
     注意：此字段可能返回 null，表示取不到有效值。
     */
    private Float [] maxValues;

    /**
     * 监控值数组，该数组和Timestamps一一对应
     注意：此字段可能返回 null，表示取不到有效值。
     */
    private Float [] minValues;

    /**
     * 监控值数组，该数组和Timestamps一一对应
     注意：此字段可能返回 null，表示取不到有效值。
     */
    private Float [] avgValues;


}
