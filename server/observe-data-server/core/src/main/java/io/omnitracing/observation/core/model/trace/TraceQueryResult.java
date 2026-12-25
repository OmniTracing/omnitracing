package io.omnitracing.observation.core.model.trace;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.util.LinkedHashMap;

/**
 * @create 2026/4/2
 * @description Trace 查询结果（包含数据和分页游标）
 */
@Data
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

    public TraceQueryResult() {
        this.traces = new LinkedHashMap<>();
    }

    public TraceQueryResult(LinkedHashMap<String, TraceBriefInfo> traces, String nextCursor) {
        this.traces = traces;
        this.nextCursor = nextCursor;
    }
}
