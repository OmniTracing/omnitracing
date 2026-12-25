package io.omnitracing.flink.jaeger.trace.processor;


import io.omnitracing.flink.jaeger.trace.processor.constants.PropertiesConstants;
import io.omnitracing.flink.jaeger.trace.processor.utils.PropConfigUtil;
import io.omnitracing.flink.jaeger.trace.processor.config.JaegerProtocolParseDeserializer;
import io.omnitracing.flink.jaeger.trace.processor.function.storage.ApiEndpointToplogyStorgeProcessFunction;
import io.omnitracing.flink.jaeger.trace.processor.function.ApiEndpointTopologyProcessFunction;
import io.omnitracing.flink.jaeger.trace.processor.function.storage.AppToplogyStorgeProcessFunction;
import io.omnitracing.flink.jaeger.trace.processor.function.ApplicationTopologyProcessFunction;
import io.omnitracing.flink.jaeger.trace.processor.model.jaeger.Span;
import io.omnitracing.flink.jaeger.trace.processor.model.jaeger.SpanWindowCollector;
import io.omnitracing.flink.jaeger.trace.processor.model.nebulagraph.WindowApiEndpointModel;
import io.omnitracing.flink.jaeger.trace.processor.model.nebulagraph.WindowApplicationDataModel;
import lombok.extern.slf4j.Slf4j;
import org.apache.flink.api.common.functions.AggregateFunction;
import org.apache.flink.api.java.utils.ParameterTool;
import org.apache.flink.streaming.api.datastream.DataStream;
import org.apache.flink.streaming.api.datastream.SingleOutputStreamOperator;
import org.apache.flink.streaming.api.environment.StreamExecutionEnvironment;
import org.apache.flink.streaming.api.windowing.assigners.TumblingProcessingTimeWindows;
import org.apache.flink.streaming.api.windowing.time.Time;
import org.apache.flink.streaming.connectors.kafka.FlinkKafkaConsumer;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.common.serialization.ByteArrayDeserializer;
import org.apache.kafka.common.serialization.StringDeserializer;

import java.util.Properties;

/**
 * @create 2024/12/30 19:50
 * @description 解析jaeger协议数据 绘制流量图
 */
@Slf4j
public class JaegerProtocolParseToTraceDataMain {

    private static final String STREAM_SPAN_COLLECT_WINDOWS_PARALLELISM = "flink.stream.span.collect.window.parallelism";
    private static final String STREAM_JAEGER_PARSE_PARALLELISM = "flink.stream.jaeger.parse.parallelism";
    private static final String STREAM_NEBULA_SINK_PARALLELISM = "flink.stream.nebula.sink.parallelism";


    public static void main(String[] args) throws Exception {
        ParameterTool parameterTool = PropConfigUtil.createParameterTool(args);
        String nebulaHost = parameterTool.get(PropertiesConstants.NEBULA_GRAPH_HOST, "localhost");
        Integer nebulaPort = parameterTool.getInt(PropertiesConstants.NEBULA_GRAPH_PORT, 9669);
        String nebulaPwd = parameterTool.get(PropertiesConstants.NEBULA_GRAPH_PWD, "root");
        String nebulaUser = parameterTool.get(PropertiesConstants.NEBULA_GRAPH_USER, "nebula");
        String nebulaSpace = parameterTool.get(PropertiesConstants.NEBULA_GRAPH_SPACE, "common");

        String broker = parameterTool.get(PropertiesConstants.KAFKA_CONSUMER_BROKERS, "localhost:9092");
        String groupId = parameterTool.get(PropertiesConstants.KAFKA_GROUP_ID, "flink-sync-group");
        Integer consumeParallelism = parameterTool.getInt(PropertiesConstants.STREAM_CONSUME_PARALLELISM, 10);
        Integer spanCollectWindowParallelism = parameterTool.getInt(STREAM_SPAN_COLLECT_WINDOWS_PARALLELISM, 30);
        Integer jaegerParseParallelism = parameterTool.getInt(STREAM_JAEGER_PARSE_PARALLELISM, 30);
        Integer nebulaSinkParallelism = parameterTool.getInt(STREAM_NEBULA_SINK_PARALLELISM, 5);
        //初始化参数配置
        StreamExecutionEnvironment env = StreamExecutionEnvironment.getExecutionEnvironment();
        env.getConfig().setGlobalJobParameters(parameterTool);
        env.getConfig().setParallelism(consumeParallelism);
        String topic = parameterTool.get(PropertiesConstants.KAFKA_CONSUMER_TOPIC, "apm_jaeger_tracing_ingester_topic");

        Properties properties = new Properties();
        properties.setProperty(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, broker);
        properties.setProperty(ConsumerConfig.GROUP_ID_CONFIG, groupId);
        properties.setProperty(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG,"latest");
        properties.setProperty(ConsumerConfig.MAX_POLL_RECORDS_CONFIG, "1500");
        properties.setProperty(ConsumerConfig.MAX_PARTITION_FETCH_BYTES_CONFIG, "52428800");
        properties.setProperty(ConsumerConfig.FETCH_MAX_BYTES_CONFIG, "52428800");
        properties.setProperty(ConsumerConfig.RECEIVE_BUFFER_CONFIG,"200000000");
        properties.setProperty(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName());
        properties.setProperty(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, ByteArrayDeserializer.class.getName());

        FlinkKafkaConsumer<Span> kafkaConsumer = new FlinkKafkaConsumer<>(topic, new JaegerProtocolParseDeserializer(), properties);

        //首次发送过来的trace数据可能不是完整的，需要接受端进行聚合
        DataStream<Span> dataStream = env.addSource(kafkaConsumer)
                .filter(span -> span!=null)
                .setParallelism(consumeParallelism)
                .name("s_jaeger_kafka_source");

        //聚合30秒内的数据流
        SingleOutputStreamOperator<SpanWindowCollector> spanWindowCollectorStream = dataStream.keyBy(span -> span.getTraceId())
                .window(TumblingProcessingTimeWindows.of(Time.seconds(30)))
                .aggregate(new AggregateFunction<Span, SpanWindowCollector, SpanWindowCollector>() {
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
                    public SpanWindowCollector merge(SpanWindowCollector o, SpanWindowCollector acc1) {
                        return null;
                    }
                })
                .setParallelism(spanCollectWindowParallelism)
                .name("s_jaeger_span_window_collector");

        //应用维度-拓扑计算
        SingleOutputStreamOperator<WindowApplicationDataModel> applicationTopologyWindowDs = spanWindowCollectorStream
                .process(new ApplicationTopologyProcessFunction())
                .setParallelism(jaegerParseParallelism)
                .name("s_app_topology_jaeger_parse_process");

        //接口维度-拓扑计算
        SingleOutputStreamOperator<WindowApiEndpointModel> apiEndpointWindowDs = spanWindowCollectorStream
                .process(new ApiEndpointTopologyProcessFunction())
                .setParallelism(jaegerParseParallelism)
                .name("s_api_endpoint_topology_jaeger_parse_process");

        //拓扑计算-写入nebula
        applicationTopologyWindowDs.process(new AppToplogyStorgeProcessFunction(nebulaHost, nebulaPort, nebulaUser, nebulaPwd, nebulaSpace))
                .setParallelism(nebulaSinkParallelism)
                .name("s_app_topology_nebula_sink_process");

        //拓扑计算-写入nebula
        apiEndpointWindowDs.process(new ApiEndpointToplogyStorgeProcessFunction(nebulaHost, nebulaPort, nebulaUser, nebulaPwd, nebulaSpace))
                .setParallelism(nebulaSinkParallelism)
                .name("s_api_endpoint_topology_nebula_sink_process");

        env.execute("jaeger_parse_execute_job");
    }

}

