package io.omnitracing.observation.core.model.trace;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.LinkedHashMap;

/**
 * Trace 查询结果（包含数据和分页游标）
 * 对应 observe-data-server POST /v1/api_server/trace/query_trace_list 响应的 data 字段
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class TraceQueryResult {

    /**
     * traceId -> TraceBriefInfo 的有序 Map
     */
    private LinkedHashMap<String, TraceBriefInfo> traces;

    /**
     * 下一页游标，为空表示没有更多数据
     */
    @JsonProperty("next_cursor")
    private String nextCursor;

    public LinkedHashMap<String, TraceBriefInfo> getTraces() {
        if (this.traces == null) {
            this.traces = new LinkedHashMap<>();
        }
        return this.traces;
    }
}
