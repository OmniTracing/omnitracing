package io.omnitracing.observation.observequeryservice.model.trace;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TraceResult {

    private List<TraceData> traces;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TraceData {
        private String traceId;
        private List<Span> spans;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Span {
        private String spanId;
        private String operationName;
        private String serviceName;
        private Long startTime;
        private Long duration;
        private Map<String, String> tags;
    }
}
