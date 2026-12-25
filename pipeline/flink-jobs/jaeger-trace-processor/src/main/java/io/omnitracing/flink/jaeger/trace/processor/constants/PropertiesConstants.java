package io.omnitracing.flink.jaeger.trace.processor.constants;

public final class PropertiesConstants {

    private PropertiesConstants() {
    }

    public static final String NEBULA_GRAPH_HOST = "nebula.graph.host";
    public static final String NEBULA_GRAPH_PORT = "nebula.graph.port";
    public static final String NEBULA_GRAPH_PWD = "nebula.graph.pwd";
    public static final String NEBULA_GRAPH_USER = "nebula.graph.user";
    public static final String NEBULA_GRAPH_SPACE = "nebula.graph.space";
    public static final String KAFKA_CONSUMER_BROKERS = "kafka.consumer.brokers";
    public static final String KAFKA_GROUP_ID = "kafka.group.id";
    public static final String KAFKA_CONSUMER_TOPIC = "kafka.consumer.topic";
    public static final String STREAM_CONSUME_PARALLELISM = "stream.consume.parallelism";
    public static final String STREAM_WINDOWS_PARALLELISM = "stream.windows.parallelism";
    public static final String STREAM_PROCESS_PARALLELISM = "stream.process.parallelism";
}
