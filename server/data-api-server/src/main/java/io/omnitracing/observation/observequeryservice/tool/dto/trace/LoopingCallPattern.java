package io.omnitracing.observation.observequeryservice.tool.dto.trace;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 循环调用模式（N+1 瓶颈检测结果）
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LoopingCallPattern {

    private String serviceName;
    private String operationName;
    private int count;
    private double totalDurationMs;
    private double avgDurationMs;
    private double percentageOfTotal;
    private String warning;
}
