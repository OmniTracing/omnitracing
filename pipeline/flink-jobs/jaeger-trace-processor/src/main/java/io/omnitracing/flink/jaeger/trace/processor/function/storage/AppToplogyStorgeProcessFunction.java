package io.omnitracing.flink.jaeger.trace.processor.function.storage;

import io.omnitracing.flink.jaeger.trace.processor.config.NebulaGraphConfig;
import io.omnitracing.flink.jaeger.trace.processor.core.NebulaTopologyWriter;
import io.omnitracing.flink.jaeger.trace.processor.model.nebulagraph.TraceDataModel;
import io.omnitracing.flink.jaeger.trace.processor.model.nebulagraph.WindowApplicationDataModel;
import lombok.extern.slf4j.Slf4j;
import org.apache.flink.configuration.Configuration;
import org.apache.flink.streaming.api.functions.ProcessFunction;
import org.apache.flink.util.Collector;

import java.net.UnknownHostException;

/**
 * Flink sink operator persisting application topology windows via {@link NebulaTopologyWriter}.
 */
@Slf4j
public class AppToplogyStorgeProcessFunction extends ProcessFunction<WindowApplicationDataModel, TraceDataModel> {

    private final NebulaGraphConfig config;
    private transient NebulaTopologyWriter writer;

    public AppToplogyStorgeProcessFunction(
            String nebulaGraphHost,
            int nebulaGraphPort,
            String nebulaGraphUser,
            String nebulaGraphPwd,
            String nebulaGraphSpace
    ) {
        this.config = new NebulaGraphConfig();
        this.config.setHost(nebulaGraphHost);
        this.config.setPort(nebulaGraphPort);
        this.config.setUsername(nebulaGraphUser);
        this.config.setPassword(nebulaGraphPwd);
        this.config.setSpace(nebulaGraphSpace);
    }

    @Override
    public void open(Configuration parameters) throws UnknownHostException {
        this.writer = new NebulaTopologyWriter(config);
        this.writer.open();
    }

    @Override
    public void processElement(
            WindowApplicationDataModel inputWindowData,
            ProcessFunction<WindowApplicationDataModel, TraceDataModel>.Context ctx,
            Collector<TraceDataModel> out
    ) {
        try {
            writer.writeApplicationWindow(inputWindowData);
        } catch (Exception e) {
            log.error("sink nebula process error", e);
        }
    }

    @Override
    public void close() {
        if (writer != null) {
            writer.close();
        }
    }
}
