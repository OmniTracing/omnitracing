package io.omnitracing.flink.jaeger.trace.processor.lite;

import io.omnitracing.flink.jaeger.trace.processor.config.NebulaGraphConfig;
import io.omnitracing.flink.jaeger.trace.processor.constants.PropertiesConstants;
import lombok.Data;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;

/**
 * Configuration loader for the zero-Flink Lite topology runner.
 * Precedence: classpath application.properties < environment variables < JVM properties < CLI args.
 */
@Data
public class LiteTopologyConfig {

    private String kafkaBootstrapServers = "localhost:9092";
    private String kafkaTopic = "jaeger-spans";
    private String kafkaGroupId = "omnitracing-jaeger-topology";
    private String kafkaAutoOffsetReset = "latest";

    private String nebulaHost = "localhost";
    private int nebulaPort = 9669;
    private String nebulaUser = "root";
    private String nebulaPassword = "nebula";
    private String nebulaSpace = "common";
    private int nebulaMaxConnections = 5;

    private int windowSeconds = 10;
    private int maxBufferedSpans = 10000;
    private long pollTimeoutMs = 1000L;
    private int healthPort = 8081;

    public static LiteTopologyConfig load(String[] args) {
        Resolver resolver = new Resolver(loadClasspathProperties(), parseCliArgs(args));
        LiteTopologyConfig config = new LiteTopologyConfig();

        config.setKafkaBootstrapServers(resolver.str(
                PropertiesConstants.KAFKA_CONSUMER_BROKERS, "KAFKA_BOOTSTRAP_SERVERS",
                "kafka.bootstrap.servers", config.getKafkaBootstrapServers()));
        config.setKafkaTopic(resolver.str(
                PropertiesConstants.KAFKA_CONSUMER_TOPIC, "KAFKA_TOPIC",
                "kafka.topic", config.getKafkaTopic()));
        config.setKafkaGroupId(resolver.str(
                PropertiesConstants.KAFKA_GROUP_ID, "KAFKA_GROUP_ID",
                "kafka.group.id", config.getKafkaGroupId()));
        config.setKafkaAutoOffsetReset(resolver.str(
                "kafka.auto.offset.reset", "KAFKA_AUTO_OFFSET_RESET",
                "kafka.auto.offset.reset", config.getKafkaAutoOffsetReset()));

        config.setNebulaHost(resolver.str(
                PropertiesConstants.NEBULA_GRAPH_HOST, "NEBULA_HOST",
                "nebula.host", config.getNebulaHost()));
        config.setNebulaPort(resolver.num(
                PropertiesConstants.NEBULA_GRAPH_PORT, "NEBULA_PORT",
                "nebula.port", config.getNebulaPort()));
        config.setNebulaUser(resolver.str(
                PropertiesConstants.NEBULA_GRAPH_USER, "NEBULA_USER",
                "nebula.user", config.getNebulaUser()));
        config.setNebulaPassword(resolver.str(
                PropertiesConstants.NEBULA_GRAPH_PWD, "NEBULA_PASSWORD",
                "nebula.password", config.getNebulaPassword()));
        config.setNebulaSpace(resolver.str(
                PropertiesConstants.NEBULA_GRAPH_SPACE, "NEBULA_SPACE",
                "nebula.space", config.getNebulaSpace()));
        config.setNebulaMaxConnections(resolver.num(
                "nebula.graph.max.connections", "NEBULA_MAX_CONNECTIONS",
                "nebula.max.connections", config.getNebulaMaxConnections()));

        config.setWindowSeconds(resolver.num(
                "topology.window.seconds", "WINDOW_SECONDS",
                "topology.window.seconds", config.getWindowSeconds()));
        config.setMaxBufferedSpans(resolver.num(
                "topology.max.buffered.spans", "MAX_BUFFERED_SPANS",
                "topology.max.buffered.spans", config.getMaxBufferedSpans()));
        config.setPollTimeoutMs(resolver.lng(
                "topology.poll.timeout.ms", "POLL_TIMEOUT_MS",
                "topology.poll.timeout.ms", config.getPollTimeoutMs()));
        config.setHealthPort(resolver.num(
                "topology.health.port", "HEALTH_PORT",
                "topology.health.port", config.getHealthPort()));
        return config;
    }

    public NebulaGraphConfig toNebulaConfig() {
        NebulaGraphConfig nebula = new NebulaGraphConfig();
        nebula.setHost(nebulaHost);
        nebula.setPort(nebulaPort);
        nebula.setUsername(nebulaUser);
        nebula.setPassword(nebulaPassword);
        nebula.setSpace(nebulaSpace);
        nebula.setMaxConnections(nebulaMaxConnections);
        return nebula;
    }

    private static Map<String, String> loadClasspathProperties() {
        Map<String, String> map = new HashMap<>();
        Properties props = new Properties();
        try (InputStream in = LiteTopologyConfig.class.getClassLoader().getResourceAsStream("application.properties")) {
            if (in != null) {
                props.load(in);
            }
        } catch (IOException ignored) {
            return map;
        }
        for (String name : props.stringPropertyNames()) {
            map.put(name, props.getProperty(name));
        }
        return map;
    }

    private static Map<String, String> parseCliArgs(String[] args) {
        Map<String, String> map = new HashMap<>();
        if (args == null) {
            return map;
        }
        for (int i = 0; i < args.length; i++) {
            String arg = args[i];
            if (!arg.startsWith("--")) {
                continue;
            }
            String key = arg.substring(2);
            if (i + 1 < args.length && !args[i + 1].startsWith("--")) {
                map.put(key, args[++i]);
            } else {
                map.put(key, "true");
            }
        }
        return map;
    }

    private static final class Resolver {
        private final Map<String, String> props;
        private final Map<String, String> cli;

        private Resolver(Map<String, String> props, Map<String, String> cli) {
            this.props = props;
            this.cli = cli;
        }

        private String str(String propKey, String envKey, String sysOrCliKey, String fallback) {
            String value = firstNonBlank(
                    cli.get(sysOrCliKey),
                    cli.get(propKey),
                    System.getProperty(sysOrCliKey),
                    System.getProperty(propKey),
                    System.getenv(envKey),
                    props.get(propKey)
            );
            return value != null ? value : fallback;
        }

        private int num(String propKey, String envKey, String sysOrCliKey, int fallback) {
            String raw = str(propKey, envKey, sysOrCliKey, null);
            return raw == null ? fallback : Integer.parseInt(raw.trim());
        }

        private long lng(String propKey, String envKey, String sysOrCliKey, long fallback) {
            String raw = str(propKey, envKey, sysOrCliKey, null);
            return raw == null ? fallback : Long.parseLong(raw.trim());
        }

        private static String firstNonBlank(String... candidates) {
            for (String candidate : candidates) {
                if (candidate != null && !candidate.isBlank()) {
                    return candidate.trim();
                }
            }
            return null;
        }
    }
}
