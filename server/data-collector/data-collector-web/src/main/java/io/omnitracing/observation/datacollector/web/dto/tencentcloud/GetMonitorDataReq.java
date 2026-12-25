package io.omnitracing.observation.datacollector.web.dto.tencentcloud;

import com.tencentcloudapi.monitor.v20180724.models.Dimension;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.Accessors;

import java.util.List;

/**
 * 获取监控数据请求参数
 * @create 2024/12/4 15:10
 */
@Data
@Accessors(chain = true)
public class GetMonitorDataReq {

    /**
     * 地域，如ap-guangzhou、ap-shanghai、ap-beijing、ap-chengdu、ap-chongqing、ap-hongkong、na-siliconvalley、na-ashburn
     */
    private String region;

    /**
     * 命名空间，如QCE/CVM。各个云产品的详细命名空间说明请参阅各个产品监控指标文档
     */
    private String namespace;

    /**
     * 指标名称，如CPUUsage，仅支持单指标拉取。各个云产品的详细指标说明请参阅各个产品监控指标文档，对应的指标英文名即为MetricName
     */
    private String metricName;

    /**
     * 实例对象的维度组合，格式为key-value键值对形式的集合。不同类型的实例字段完全不同，
     * 如CVM为[{"Name":"InstanceId","Value":"ins-j0hk02zo"}]，
     * Ckafka为[{"Name":"instanceId","Value":"ckafka-l49k54dd"}]，
     * COS为[{"Name":"appid","Value":"1258344699"},{"Name":"bucket","Value":"rig-1258344699"}]。
     * 各个云产品的维度请参阅各个产品监控指标文档，对应的维度列即为维度组合的key，value为key对应的值。单请求最多支持批量拉取10个实例的监控数据。
     */
    private List<List<Dimension>> dimensions;

    /**
     * 统计周期，单位为秒，如60、300、3600、86400
     */
    private Long period;

    /**
     * 起始时间，如2018-09-22T19:51:23+08:00
     * 示例值：2019-03-24T10:51:23+08:00
     */
    private String startTime;

    /**
     * 结束时间，如2018-09-22T20:51:23+08:00，默认为当前时间。 EndTime不能小于StartTime
     * 示例值：2019-03-24T20:51:23+08:00
     */
    private String endTime;

    /**
     * 返回多种统计方式数据。avg, max, min (1,2,4)可以自由组合
     * 示例值：1
     */
    private Long SpecifyStatistics;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class InstanceInfo {

        /**
         * 维度组合
         */
        List<Dimension> dimensions;
    }
}
