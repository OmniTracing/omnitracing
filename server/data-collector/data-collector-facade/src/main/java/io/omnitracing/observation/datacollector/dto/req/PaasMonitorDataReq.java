package io.omnitracing.observation.datacollector.dto.req;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serializable;
import java.util.Date;

/**
 * @create 2025/2/28 14:43
 */
@Data
@Accessors(chain = true)
public class PaasMonitorDataReq implements Serializable {

    /**
     * 开始时间
     */
    private Date startTime;

    /**
     * 结束时间
     */
    private Date endTime;

    /**
     * 业务组ID
     */
    private Long groupId;

    /**
     * 服务名
     */
    private String service;

    /**
     * 实例ID
     */
    private String instanceId;

    /**
     * 指标名
     */
    private String metricName;

    /**
     * 统计周期，单位为秒，如60、300、3600、86400
     */
    private Long period;

}
