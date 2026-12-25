package io.omnitracing.observation.observequeryservice.tool.dto.trace;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 慢 Span 信息
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SlowSpanInfo {

    private String spanId;
    private String serviceName;
    private String operationName;
    private double durationMs;
    private double selfTimeMs;
}
