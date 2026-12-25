package io.omnitracing.observation.observequeryservice.model.trace;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * trace 列表查询请求模型
 * 接口: POST /v1/api_server/trace/query_trace_list
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TraceListQueryRequest {

    private String namespace;

    @JsonProperty("service_name")
    private String serviceName;

    private String cursor;

    private Integer limit = 20;

    private List<TagFilter> tags;

    @JsonProperty("start_time")
    private Long startTime;

    @JsonProperty("end_time")
    private Long endTime;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TagFilter {
        private String name;
        private List<String> values;
    }
}
