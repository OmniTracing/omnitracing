package io.omnitracing.flink.jaeger.trace.processor.model.jaeger;

import lombok.Data;

/**
 * @create 2025/7/15 11:31
 * @description TODO
 */
@Data
public class ReportTraceId {
    private String traceId;
    private boolean report;
}
