package io.omnitracing.observation.core.web.request;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;

/**
 * Structured log query payload compatible with data-api-server POST /v2/api_server/log/queryLogs.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LogStructuredQueryRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    private String serviceName;
    private String namespace;
    private String instanceId;
    private String query;
    private FilterGroup filterGroup;
    private Long start;
    private Long end;
    @Builder.Default
    private int limit = 50;
    @Builder.Default
    private int offset = 0;
    @Builder.Default
    private int sortType = 1;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FilterGroup implements Serializable {
        private static final long serialVersionUID = 1L;
        @Builder.Default
        private String logical = "AND";
        private List<FieldFilter> filters;
        private List<FilterGroup> groups;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FieldFilter implements Serializable {
        private static final long serialVersionUID = 1L;
        private String field;
        @Builder.Default
        private String operator = "EQUALS";
        private Object value;
    }
}
