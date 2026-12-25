package io.omnitracing.flink.otlp.trace.processor.model.otlp;


import lombok.Data;

import java.util.List;

/**
 * @create 2024/11/29 10:37
 * @description
 */
@Data
public class ScopeSpan {

    private List<Span> spans;
}
