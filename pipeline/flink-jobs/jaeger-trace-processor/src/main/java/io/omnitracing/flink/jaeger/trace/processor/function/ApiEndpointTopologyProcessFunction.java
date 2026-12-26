package io.omnitracing.flink.jaeger.trace.processor.function;

import io.omnitracing.flink.jaeger.trace.processor.core.TopologyWindowProcessor;
import io.omnitracing.flink.jaeger.trace.processor.model.jaeger.Span;
import io.omnitracing.flink.jaeger.trace.processor.model.jaeger.SpanWindowCollector;
import io.omnitracing.flink.jaeger.trace.processor.model.nebulagraph.WindowApiEndpointModel;
import lombok.extern.slf4j.Slf4j;
import org.apache.flink.configuration.Configuration;
import org.apache.flink.streaming.api.functions.ProcessFunction;
import org.apache.flink.util.Collector;

import java.util.List;
import java.util.Map;

/**
 * Flink operator extracting API endpoint topology via {@link TopologyWindowProcessor}.
 */
@Slf4j
public class ApiEndpointTopologyProcessFunction extends ProcessFunction<SpanWindowCollector, WindowApiEndpointModel> {

    private transient TopologyWindowProcessor processor;

    @Override
    public void open(Configuration parameters) throws Exception {
        super.open(parameters);
        this.processor = new TopologyWindowProcessor();
    }

    @Override
    public void processElement(
            SpanWindowCollector spanWindowCollector,
            ProcessFunction<SpanWindowCollector, WindowApiEndpointModel>.Context context,
            Collector<WindowApiEndpointModel> collector
    ) {
        try {
            if (spanWindowCollector == null || spanWindowCollector.getSpans() == null) {
                return;
            }
            Map<String, List<Span>> spansByTraceId = TopologyWindowProcessor.groupByTraceId(spanWindowCollector.getSpans());
            List<WindowApiEndpointModel> filtered = processor.processApiEndpointTopology(spansByTraceId);
            for (WindowApiEndpointModel window : filtered) {
                collector.collect(window);
            }
        } catch (Exception e) {
            log.error("process span window collector error", e);
        }
    }
}
