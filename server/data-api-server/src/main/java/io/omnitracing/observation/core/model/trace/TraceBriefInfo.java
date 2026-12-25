package io.omnitracing.observation.core.model.trace;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * Trace 概要信息（按 traceId 聚合后的结果）
 * 对应 observe-data-server 中的 TraceBriefInfo
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class TraceBriefInfo {

    /**
     * traceId
     */
    private String traceId;

    /**
     * 入口 API（根 span 的 operationName）
     */
    private String api;

    /**
     * 整条 trace 的总耗时（微秒）
     */
    private long duration;

    /**
     * trace 开始时间（毫秒时间戳）
     */
    private long startTime;

    /**
     * 是否成功（所有 span 都没有 error tag）
     */
    private boolean success;

    /**
     * 涉及的服务名及每个服务的 span 数量
     */
    @JsonProperty("serviceCount")
    private Map<String, Integer> serviceCount;
}
