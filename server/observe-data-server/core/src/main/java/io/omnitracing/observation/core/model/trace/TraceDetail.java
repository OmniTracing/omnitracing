package io.omnitracing.observation.core.model.trace;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * @create 2026/4/2
 * @description Trace 详情（Jaeger UI 格式，包含 spans 和 processes）
 */
@Data
public class TraceDetail {

    /**
     * traceId
     */
    @JsonProperty("traceID")
    private String traceID;

    /**
     * 该 trace 下的所有 span 列表
     */
    private List<Map<String, Object>> spans = new ArrayList<>();

    /**
     * 进程信息，key 为 processID（如 p1, p2...），value 为进程详情（serviceName + tags）
     */
    private Map<String, Object> processes = new LinkedHashMap<>();

    /**
     * 告警信息
     */
    private Object warnings;
}
