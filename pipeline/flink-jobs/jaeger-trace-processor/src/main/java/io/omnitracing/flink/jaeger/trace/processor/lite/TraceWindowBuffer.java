package io.omnitracing.flink.jaeger.trace.processor.lite;

import io.omnitracing.flink.jaeger.trace.processor.model.jaeger.Span;
import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.LongSupplier;

/**
 * Bounded tumbling time window buffering parsed Jaeger spans grouped by traceId.
 */
public class TraceWindowBuffer {

    private final long windowMs;
    private final int maxBufferedSpans;
    private final LongSupplier clockMs;

    private Map<String, List<Span>> spansByTraceId = new HashMap<>();
    private int spanCount = 0;
    private long windowStartMs;

    public TraceWindowBuffer(long windowMs, int maxBufferedSpans) {
        this(windowMs, maxBufferedSpans, System::currentTimeMillis);
    }

    public TraceWindowBuffer(long windowMs, int maxBufferedSpans, LongSupplier clockMs) {
        if (windowMs <= 0) {
            throw new IllegalArgumentException("windowMs must be positive");
        }
        if (maxBufferedSpans <= 0) {
            throw new IllegalArgumentException("maxBufferedSpans must be positive");
        }
        this.windowMs = windowMs;
        this.maxBufferedSpans = maxBufferedSpans;
        this.clockMs = clockMs;
        this.windowStartMs = clockMs.getAsLong();
    }

    public void add(Span span) {
        if (span == null || StringUtils.isBlank(span.getTraceId())) {
            return;
        }
        spansByTraceId.computeIfAbsent(span.getTraceId(), key -> new ArrayList<>()).add(span);
        spanCount++;
    }

    public boolean shouldFlush() {
        if (spanCount == 0) {
            return false;
        }
        if (spanCount >= maxBufferedSpans) {
            return true;
        }
        return clockMs.getAsLong() - windowStartMs >= windowMs;
    }

    public Map<String, List<Span>> drain() {
        Map<String, List<Span>> snapshot = spansByTraceId;
        this.spansByTraceId = new HashMap<>();
        this.spanCount = 0;
        this.windowStartMs = clockMs.getAsLong();
        return snapshot;
    }

    public int size() {
        return spanCount;
    }
}
