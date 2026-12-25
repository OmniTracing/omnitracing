package io.omnitracing.observation.datacollector.web.dto.report;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * paas上报指标定义
 * @create 2024/12/6 15:06
 */
@Data
@Accessors(chain = true)
public class PaasReportMetric {

    /**
     * 指标名，cpu使用率、内存使用率
     * cd_redis_cpu_rate
     * 等
     */
    private String metricName;

    /**
     * 实例ID，对应腾讯云的ID
     */
    private String instanceId;

    /**
     * 实例类型，redis、mysql、nginx、tomcat
     */
    private String instanceType;

    /**
     * ip
     */
    private String ip;

    /**
     * 端口
     */
    private Integer port;

    /**
     * 时间戳, 精确到秒
     * 1733380530
     */
    private Long timestamps;

    /**
     * 值
     */
    private Float Value;

    /**
     * 单位，ms、%、GB等
     */
    private String unit;

    /**
     * 统计周期 5s
     */
    private Long period;

    /**
     * 命名空间，腾讯云定义的,如：QCE/CDB
     */
    private String namespace;

    /**
     * 区域
     */
    private String region;

    /**
     * 实例名称
     */
    private String instanceName;

    /**
     * 团队分组
     */
    private String teamGroup;

    /**
     * 环境
     */
    private String env;

}
