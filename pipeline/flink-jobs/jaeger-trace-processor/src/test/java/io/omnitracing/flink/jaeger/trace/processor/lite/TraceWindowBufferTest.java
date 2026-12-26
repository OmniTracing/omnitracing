package io.omnitracing.flink.jaeger.trace.processor.lite;

import io.omnitracing.flink.jaeger.trace.processor.model.jaeger.Span;
import org.junit.Test;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class TraceWindowBufferTest {

    @Test
    public void flushesOnTimeWindowAndResetsState() {
        AtomicLong now = new AtomicLong(1000L);
        TraceWindowBuffer buffer = new TraceWindowBuffer(5000L, 100, now::get);

        assertFalse(buffer.shouldFlush());
        buffer.add(null);
        buffer.add(span(""));
        assertEquals(0, buffer.size());

        buffer.add(span("trace-1"));
        buffer.add(span("trace-1"));
        buffer.add(span("trace-2"));
        assertEquals(3, buffer.size());
        assertFalse(buffer.shouldFlush());

        now.set(5999L);
        assertFalse(buffer.shouldFlush());

        now.set(6000L);
        assertTrue(buffer.shouldFlush());

        Map<String, List<Span>> drained = buffer.drain();
        assertEquals(2, drained.size());
        assertEquals(2, drained.get("trace-1").size());
        assertEquals(1, drained.get("trace-2").size());
        assertEquals(0, buffer.size());
        assertFalse(buffer.shouldFlush());
    }

    @Test
    public void flushesWhenMaxBufferedSpansReached() {
        AtomicLong now = new AtomicLong(1000L);
        TraceWindowBuffer buffer = new TraceWindowBuffer(60_000L, 2, now::get);

        buffer.add(span("trace-a"));
        assertFalse(buffer.shouldFlush());

        buffer.add(span("trace-b"));
        assertTrue(buffer.shouldFlush());
    }

    private static Span span(String traceId) {
        Span s = new Span();
        s.setTraceId(traceId);
        return s;
    }
}
