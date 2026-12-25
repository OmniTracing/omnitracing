package io.omnitracing.observation.core.model.trace;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.util.List;

/**
 * @create 2026/4/2
 * @description Trace Span 查询请求参数
 */
@Data
public class TraceSpanQueryRequest {

    /**
     * 命名空间
     */
    private String namespace;

    /**
     * 服务名称
     */
    @JsonProperty("service_name")
    private String serviceName;

    /**
     * span 名称
     */
    @JsonProperty("span_name")
    private String spanName;

    /**
     * 游标，用于分页
     */
    private String cursor;

    /**
     * 返回条数限制
     */
    private int limit = 20;

    /**
     * tag 过滤条件列表
     */
    private List<TagFilter> tags;

    /**
     * 开始时间（毫秒时间戳）
     */
    @JsonProperty("start_time")
    private Long startTime;

    /**
     * 结束时间（毫秒时间戳）
     */
    @JsonProperty("end_time")
    private Long endTime;

    /**
     * 最小耗时（毫秒）
     */
    @JsonProperty("duration_gte")
    private Long durationGte;

    /**
     * 最大耗时（毫秒）
     */
    @JsonProperty("duration_lte")
    private Long durationLte;
}
