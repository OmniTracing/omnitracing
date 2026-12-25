package io.omnitracing.observation.observequeryservice.model.log;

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
public class LogResult {

    private String status;
    private LogData data;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class LogData {
        private String resultType;
        private List<LogStream> result;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class LogStream {
        private Map<String, String> stream;
        private List<List<String>> values;
    }
}
