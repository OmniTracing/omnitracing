package io.omnitracing.observation.observequeryservice.tool.dto.trace;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * 错误 Span 信息
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ErrorSpanInfo {

    private String spanId;
    private String serviceName;
    private String operationName;
    private double durationMs;
    private String errorMessage;
    private String errorType;
    private Map<String, String> keyTags;
}
