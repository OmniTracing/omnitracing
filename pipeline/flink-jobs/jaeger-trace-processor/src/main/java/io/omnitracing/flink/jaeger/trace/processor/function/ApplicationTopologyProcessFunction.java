package io.omnitracing.flink.jaeger.trace.processor.function;

import io.omnitracing.flink.jaeger.trace.processor.core.TopologyWindowProcessor;
import io.omnitracing.flink.jaeger.trace.processor.model.jaeger.Span;
import io.omnitracing.flink.jaeger.trace.processor.model.jaeger.SpanWindowCollector;
import io.omnitracing.flink.jaeger.trace.processor.model.nebulagraph.WindowApplicationDataModel;
import lombok.extern.slf4j.Slf4j;
import org.apache.flink.configuration.Configuration;
import org.apache.flink.streaming.api.functions.ProcessFunction;
import org.apache.flink.util.Collector;

import java.util.List;
import java.util.Map;

/**
 * Flink operator extracting application-level topology via {@link TopologyWindowProcessor}.
 */
@Slf4j
public class ApplicationTopologyProcessFunction extends ProcessFunction<SpanWindowCollector, WindowApplicationDataModel> {

    private transient TopologyWindowProcessor processor;

    @Override
    public void open(Configuration parameters) throws Exception {
        super.open(parameters);
        this.processor = new TopologyWindowProcessor();
    }

    @Override
    public void processElement(
            SpanWindowCollector spanWindowCollector,
            ProcessFunction<SpanWindowCollector, WindowApplicationDataModel>.Context context,
            Collector<WindowApplicationDataModel> collector
    ) {
        try {
            if (spanWindowCollector == null || spanWindowCollector.getSpans() == null) {
                return;
            }
            Map<String, List<Span>> spansByTraceId = TopologyWindowProcessor.groupByTraceId(spanWindowCollector.getSpans());
            List<WindowApplicationDataModel> filtered = processor.processApplicationTopology(spansByTraceId);
            for (WindowApplicationDataModel window : filtered) {
                collector.collect(window);
            }
        } catch (Exception e) {
            log.error("process span window collector error", e);
        }
    }
}
