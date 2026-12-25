package io.omnitracing.flink.otlp.trace.processor.model.otlp;

import java.util.List;

/**
 * @date 2025/2/12
 * @description
 */
public class OtlpData {

    private List<ResourceSpan> resourceSpans;

    public List<ResourceSpan> getResourceSpans() {
        return resourceSpans;
    }

    public void setResourceSpans(List<ResourceSpan> resourceSpans) {
        this.resourceSpans = resourceSpans;
    }
}
