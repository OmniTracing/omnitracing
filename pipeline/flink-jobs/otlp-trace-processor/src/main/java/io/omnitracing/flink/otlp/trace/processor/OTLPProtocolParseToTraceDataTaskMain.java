package io.omnitracing.flink.otlp.trace.processor;

import io.omnitracing.flink.otlp.trace.processor.constants.PropertiesConstants;
import io.omnitracing.flink.otlp.trace.processor.utils.PropConfigUtil;
import io.omnitracing.flink.otlp.trace.processor.config.OtlpParseDeserializer;
import io.omnitracing.flink.otlp.trace.processor.function.NebulaGraphStorgeProcessFunction;
import io.omnitracing.flink.otlp.trace.processor.function.OtlpProcessFunction;
import io.omnitracing.flink.otlp.trace.processor.model.nebulagraph.ProtocolDataModel;
import io.omnitracing.flink.otlp.trace.processor.model.nebulagraph.WindowDataModel;
import io.omnitracing.flink.otlp.trace.processor.model.otlp.OtlpData;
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
 * @description 解析OTLP协议数据内容
 */
@Slf4j
public class OTLPProtocolParseToTraceDataTaskMain {

    public static void main(String[] args) throws Exception {
        ParameterTool parameterTool = PropConfigUtil.createParameterTool(args);
        String nebulaHost = parameterTool.get(PropertiesConstants.NEBULA_GRAPH_HOST, "localhost");
        Integer nebulaPort = parameterTool.getInt(PropertiesConstants.NEBULA_GRAPH_PORT, 9669);
        String nebulaPwd = parameterTool.get(PropertiesConstants.NEBULA_GRAPH_PWD, "root");
        String nebulaUser = parameterTool.get(PropertiesConstants.NEBULA_GRAPH_USER, "nebula");
        String nebulaSpace = parameterTool.get(PropertiesConstants.NEBULA_GRAPH_SPACE, "common");

        String broker = parameterTool.get(PropertiesConstants.KAFKA_CONSUMER_BROKERS, "localhost:9092");
        String groupId = parameterTool.get(PropertiesConstants.KAFKA_GROUP_ID, "flink-sync-group");
        Integer consumeParallelism = parameterTool.getInt(PropertiesConstants.STREAM_CONSUME_PARALLELISM, 36);
        Integer windowParallelism = parameterTool.getInt(PropertiesConstants.STREAM_WINDOWS_PARALLELISM, 36);
        Integer processParallelism = parameterTool.getInt(PropertiesConstants.STREAM_PROCESS_PARALLELISM, 36);
        //初始化参数配置
        StreamExecutionEnvironment env = StreamExecutionEnvironment.getExecutionEnvironment();
        env.getConfig().setGlobalJobParameters(parameterTool);
        String topic = parameterTool.get(PropertiesConstants.KAFKA_CONSUMER_TOPIC, "apm_otlp_tracing_data_topic");

        Properties properties = new Properties();
        properties.setProperty(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, broker);
        properties.setProperty(ConsumerConfig.GROUP_ID_CONFIG, groupId);
        properties.setProperty(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG,"earliest");
        properties.setProperty(ConsumerConfig.MAX_POLL_RECORDS_CONFIG, "1000");
        properties.setProperty(ConsumerConfig.MAX_PARTITION_FETCH_BYTES_CONFIG, "52428800");
        properties.setProperty(ConsumerConfig.FETCH_MAX_BYTES_CONFIG, "52428800");
        properties.setProperty(ConsumerConfig.RECEIVE_BUFFER_CONFIG,"200000000");
        properties.setProperty(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName());
        properties.setProperty(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, ByteArrayDeserializer.class.getName());

        FlinkKafkaConsumer<OtlpData> kafkaConsumer = new FlinkKafkaConsumer<>(topic, new OtlpParseDeserializer(), properties);

        //首次发送过来的trace数据可能不是完整的，需要接收端进行聚合
        DataStream<OtlpData> dataStream = env.addSource(kafkaConsumer)
                .setParallelism(consumeParallelism)
                .name("s_otlp_kafka_source");

        //一对多转换
        SingleOutputStreamOperator<ProtocolDataModel> traceDataCollectStream = dataStream.process(new OtlpProcessFunction()).setParallelism(processParallelism);
        SingleOutputStreamOperator<WindowDataModel> windowDataStream = traceDataCollectStream
                //相同traceId的路由到一个算子
                .keyBy(protocolDataModel -> protocolDataModel.getTraceId())
                .window(TumblingProcessingTimeWindows.of(Time.seconds(10)))
                .aggregate(new AggregateFunction<ProtocolDataModel, WindowDataModel, WindowDataModel>() {

                    @Override
                    public WindowDataModel createAccumulator() {
                        return new WindowDataModel();
                    }

                    @Override
                    public WindowDataModel add(ProtocolDataModel protocolDataModel, WindowDataModel windowDataModel) {
                        //点聚合
                        windowDataModel.getVertexDataModelSet().addAll(protocolDataModel.getVertexDataModelSet());
                        windowDataModel.getEdgeDataModelSet().addAll(protocolDataModel.getEdgeDataModelSet());
                        return windowDataModel;
                    }

                    @Override
                    public WindowDataModel getResult(WindowDataModel windowDataModel) {
                        return windowDataModel;
                    }


                    @Override
                    public WindowDataModel merge(WindowDataModel windowDataModel, WindowDataModel acc1) {
                        return null;
                    }
                })
                .setParallelism(windowParallelism);
        //开窗口处理数据一致性
        windowDataStream.process(new NebulaGraphStorgeProcessFunction(nebulaHost, nebulaPort, nebulaUser, nebulaPwd, nebulaSpace));
        env.execute("otlp_parse_job-execute-job");
    }



}

