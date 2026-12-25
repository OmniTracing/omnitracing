package io.omnitracing.flink.otlp.trace.processor.model.otlp;

import lombok.Data;

import java.util.List;

/**
 * @create 2024/11/28 21:03
 * @description
 */
@Data
public class ResourceSpan {

    private Resource resource;

    private List<ScopeSpan> scopeSpans;
}
