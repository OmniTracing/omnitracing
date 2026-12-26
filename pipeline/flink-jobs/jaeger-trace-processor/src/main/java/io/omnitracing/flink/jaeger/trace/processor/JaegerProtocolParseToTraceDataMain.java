package io.omnitracing.flink.jaeger.trace.processor;

import io.omnitracing.flink.jaeger.trace.processor.config.JaegerProtocolParseDeserializer;
import io.omnitracing.flink.jaeger.trace.processor.constants.PropertiesConstants;
import io.omnitracing.flink.jaeger.trace.processor.function.ApiEndpointTopologyProcessFunction;
import io.omnitracing.flink.jaeger.trace.processor.function.ApplicationTopologyProcessFunction;
import io.omnitracing.flink.jaeger.trace.processor.function.storage.ApiEndpointToplogyStorgeProcessFunction;
import io.omnitracing.flink.jaeger.trace.processor.function.storage.AppToplogyStorgeProcessFunction;
import io.omnitracing.flink.jaeger.trace.processor.model.jaeger.Span;
import io.omnitracing.flink.jaeger.trace.processor.model.jaeger.SpanWindowCollector;
import io.omnitracing.flink.jaeger.trace.processor.model.nebulagraph.WindowApiEndpointModel;
import io.omnitracing.flink.jaeger.trace.processor.model.nebulagraph.WindowApplicationDataModel;
import io.omnitracing.flink.jaeger.trace.processor.utils.PropConfigUtil;
import lombok.extern.slf4j.Slf4j;
import org.apache.flink.api.common.eventtime.WatermarkStrategy;
import org.apache.flink.api.common.functions.AggregateFunction;
import org.apache.flink.api.java.utils.ParameterTool;
import org.apache.flink.connector.kafka.source.KafkaSource;
import org.apache.flink.connector.kafka.source.enumerator.initializer.OffsetsInitializer;
import org.apache.flink.streaming.api.datastream.DataStream;
import org.apache.flink.streaming.api.datastream.SingleOutputStreamOperator;
import org.apache.flink.streaming.api.environment.StreamExecutionEnvironment;
import org.apache.flink.streaming.api.windowing.assigners.TumblingProcessingTimeWindows;
import org.apache.flink.streaming.api.windowing.time.Time;
import org.apache.kafka.clients.consumer.ConsumerConfig;

import java.util.Properties;

/**
 * Flink 1.20 DataStream job extracting service and API endpoint topology from Jaeger spans.
 */
@Slf4j
public class JaegerProtocolParseToTraceDataMain {

    private static final String STREAM_SPAN_COLLECT_WINDOWS_PARALLELISM = "flink.stream.span.collect.window.parallelism";
    private static final String STREAM_JAEGER_PARSE_PARALLELISM = "flink.stream.jaeger.parse.parallelism";
    private static final String STREAM_NEBULA_SINK_PARALLELISM = "flink.stream.nebula.sink.parallelism";
    private static final String WINDOW_SECONDS_KEY = "topology.window.seconds";
    private static final String OFFSET_RESET_KEY = "kafka.auto.offset.reset";

    public static void main(String[] args) throws Exception {
        ParameterTool params = PropConfigUtil.createParameterTool(args);
        String nebulaHost = params.get(PropertiesConstants.NEBULA_GRAPH_HOST, "localhost");
        int nebulaPort = params.getInt(PropertiesConstants.NEBULA_GRAPH_PORT, 9669);
        String nebulaPwd = params.get(PropertiesConstants.NEBULA_GRAPH_PWD, "nebula");
        String nebulaUser = params.get(PropertiesConstants.NEBULA_GRAPH_USER, "root");
        String nebulaSpace = params.get(PropertiesConstants.NEBULA_GRAPH_SPACE, "common");

        int consumeParallelism = params.getInt(PropertiesConstants.STREAM_CONSUME_PARALLELISM, 1);
        int windowParallelism = params.getInt(
                STREAM_SPAN_COLLECT_WINDOWS_PARALLELISM,
                params.getInt(PropertiesConstants.STREAM_WINDOWS_PARALLELISM, 1));
        int parseParallelism = params.getInt(
                STREAM_JAEGER_PARSE_PARALLELISM,
                params.getInt(PropertiesConstants.STREAM_PROCESS_PARALLELISM, 1));
        int sinkParallelism = params.getInt(STREAM_NEBULA_SINK_PARALLELISM, 1);
        int windowSeconds = params.getInt(WINDOW_SECONDS_KEY, 30);

        StreamExecutionEnvironment env = StreamExecutionEnvironment.getExecutionEnvironment();
        env.getConfig().setGlobalJobParameters(params);
        env.setParallelism(consumeParallelism);

        KafkaSource<Span> kafkaSource = buildKafkaSource(params);
        DataStream<Span> dataStream = env
                .fromSource(kafkaSource, WatermarkStrategy.noWatermarks(), "s_jaeger_kafka_source")
                .setParallelism(consumeParallelism);

        SingleOutputStreamOperator<SpanWindowCollector> windowStream = dataStream
                .keyBy(Span::getTraceId)
                .window(TumblingProcessingTimeWindows.of(Time.seconds(windowSeconds)))
                .aggregate(new SpanWindowAggregate())
                .setParallelism(windowParallelism)
                .name("s_jaeger_span_window_collector");

        SingleOutputStreamOperator<WindowApplicationDataModel> appStream = windowStream
                .process(new ApplicationTopologyProcessFunction())
                .setParallelism(parseParallelism)
                .name("s_app_topology_jaeger_parse_process");

        SingleOutputStreamOperator<WindowApiEndpointModel> apiStream = windowStream
                .process(new ApiEndpointTopologyProcessFunction())
                .setParallelism(parseParallelism)
                .name("s_api_endpoint_topology_jaeger_parse_process");

        appStream.process(new AppToplogyStorgeProcessFunction(
                        nebulaHost, nebulaPort, nebulaUser, nebulaPwd, nebulaSpace))
                .setParallelism(sinkParallelism)
                .name("s_app_topology_nebula_sink_process");

        apiStream.process(new ApiEndpointToplogyStorgeProcessFunction(
                        nebulaHost, nebulaPort, nebulaUser, nebulaPwd, nebulaSpace))
                .setParallelism(sinkParallelism)
                .name("s_api_endpoint_topology_nebula_sink_process");

        env.execute("jaeger_parse_execute_job");
    }

    private static KafkaSource<Span> buildKafkaSource(ParameterTool params) {
        String broker = params.get(PropertiesConstants.KAFKA_CONSUMER_BROKERS, "localhost:9092");
        String groupId = params.get(PropertiesConstants.KAFKA_GROUP_ID, "omnitracing-jaeger-topology");
        String topic = params.get(PropertiesConstants.KAFKA_CONSUMER_TOPIC, "jaeger-spans");
        String offsetReset = params.get(OFFSET_RESET_KEY, "latest");
        OffsetsInitializer startingOffsets = "earliest".equalsIgnoreCase(offsetReset)
                ? OffsetsInitializer.earliest()
                : OffsetsInitializer.latest();

        return KafkaSource.<Span>builder()
                .setBootstrapServers(broker)
                .setTopics(topic)
                .setGroupId(groupId)
                .setStartingOffsets(startingOffsets)
                .setDeserializer(new JaegerProtocolParseDeserializer())
                .setProperties(buildKafkaProperties(params))
                .build();
    }

    private static Properties buildKafkaProperties(ParameterTool params) {
        Properties properties = new Properties();
        properties.setProperty(ConsumerConfig.MAX_POLL_RECORDS_CONFIG, params.get("kafka.max.poll.records", "500"));
        properties.setProperty(ConsumerConfig.FETCH_MAX_BYTES_CONFIG, params.get("kafka.fetch.max.bytes", "2097152"));
        properties.setProperty(
                ConsumerConfig.MAX_PARTITION_FETCH_BYTES_CONFIG,
                params.get("kafka.max.partition.fetch.bytes", "1048576"));
        return properties;
    }

    private static final class SpanWindowAggregate
            implements AggregateFunction<Span, SpanWindowCollector, SpanWindowCollector> {

        @Override
        public SpanWindowCollector createAccumulator() {
            return new SpanWindowCollector();
        }

        @Override
        public SpanWindowCollector add(Span span, SpanWindowCollector collector) {
            if (span != null) {
                collector.getSpans().add(span);
            }
            return collector;
        }

        @Override
        public SpanWindowCollector getResult(SpanWindowCollector collector) {
            return collector;
        }

        @Override
        public SpanWindowCollector merge(SpanWindowCollector left, SpanWindowCollector right) {
            if (left == null) {
                return right;
            }
            if (right != null) {
                left.getSpans().addAll(right.getSpans());
            }
            return left;
        }
    }
}
