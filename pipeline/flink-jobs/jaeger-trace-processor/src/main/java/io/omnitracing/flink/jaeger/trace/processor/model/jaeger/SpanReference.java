package io.omnitracing.flink.jaeger.trace.processor.model.jaeger;

import lombok.Data;

/**
 * @date 2025/3/5
 * @description span之间的调用关系
 */
@Data
public class SpanReference {

    private String traceId;
    //调用者spanId
    private String spanId;
}
