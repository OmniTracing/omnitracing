package io.omnitracing.observation.core.model.trace;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Trace 详情（Jaeger UI 格式，包含 spans 和 processes，与 observe-data-server 对齐）
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TraceDetail {

    /**
     * traceId
     */
    @JsonProperty("traceID")
    @JsonAlias({"traceId", "traceID"})
    private String traceID;

    /**
     * 该 trace 下的所有 span 列表
     */
    @Builder.Default
    private List<Map<String, Object>> spans = new ArrayList<>();

    /**
     * 进程信息，key 为 processID（如 p1, p2...），value 为进程详情（serviceName + tags）
     */
    @Builder.Default
    private Map<String, Object> processes = new LinkedHashMap<>();

    /**
     * 告警信息
     */
    private Object warnings;

    public String getTraceId() {
        return traceID;
    }

    public void setTraceId(String traceId) {
        this.traceID = traceId;
    }

    /**
     * 根据 processId 获取对应的微服务名称
     */
    public String getServiceNameByProcessId(String processId) {
        if (processId == null || processes == null) {
            return null;
        }
        Object processObj = processes.get(processId);
        if (processObj instanceof Map) {
            Map<?, ?> processMap = (Map<?, ?>) processObj;
            Object serviceName = processMap.get("serviceName");
            return serviceName != null ? String.valueOf(serviceName) : null;
        }
        return null;
    }
}
