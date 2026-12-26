package io.omnitracing.flink.jaeger.trace.processor.lite;

import com.sun.net.httpserver.HttpServer;
import io.omnitracing.flink.jaeger.trace.processor.core.JaegerSpanParser;
import io.omnitracing.flink.jaeger.trace.processor.core.NebulaTopologyWriter;
import io.omnitracing.flink.jaeger.trace.processor.core.TopologyWindowProcessor;
import io.omnitracing.flink.jaeger.trace.processor.model.jaeger.Span;
import io.omnitracing.flink.jaeger.trace.processor.model.nebulagraph.WindowApiEndpointModel;
import io.omnitracing.flink.jaeger.trace.processor.model.nebulagraph.WindowApplicationDataModel;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.errors.WakeupException;
import org.apache.kafka.common.serialization.ByteArrayDeserializer;
import org.apache.kafka.common.serialization.StringDeserializer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Zero-Flink standalone Kafka-to-NebulaGraph topology processor for Lite/Demo deployments.
 */
@Slf4j
public class JaegerTopologyLiteMain {

    private static final long INITIAL_BACKOFF_MS = 2000L;
    private static final long MAX_BACKOFF_MS = 30000L;

    private final AtomicBoolean running = new AtomicBoolean(true);
    private final JaegerSpanParser parser = new JaegerSpanParser();
    private final TopologyWindowProcessor processor = new TopologyWindowProcessor();
    private final LiteTopologyConfig config;
    private final TraceWindowBuffer buffer;
    private final NebulaTopologyWriter writer;

    public JaegerTopologyLiteMain(LiteTopologyConfig config) {
        this.config = config;
        this.buffer = new TraceWindowBuffer(config.getWindowSeconds() * 1000L, config.getMaxBufferedSpans());
        this.writer = new NebulaTopologyWriter(config.toNebulaConfig());
    }

    public static void main(String[] args) throws Exception {
        LiteTopologyConfig config = LiteTopologyConfig.load(args);
        if (hasFlag(args, "--self-check")) {
            runSelfCheck(config);
            return;
        }
        new JaegerTopologyLiteMain(config).run();
    }

    private static boolean hasFlag(String[] args, String flag) {
        return args != null && Arrays.asList(args).contains(flag);
    }

    private static void runSelfCheck(LiteTopologyConfig config) {
        JaegerSpanParser parser = new JaegerSpanParser();
        TopologyWindowProcessor processor = new TopologyWindowProcessor();
        TraceWindowBuffer buffer = new TraceWindowBuffer(
                config.getWindowSeconds() * 1000L, config.getMaxBufferedSpans());
        Runtime rt = Runtime.getRuntime();
        long usedMb = (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024);
        long maxMb = rt.maxMemory() / (1024 * 1024);
        log.info(
                "Lite self-check OK: topic={}, nebula={}:{}/{}, window={}s, maxSpans={}, "
                        + "components=[{}, {}, {}], heapUsed={}MiB, heapMax={}MiB",
                config.getKafkaTopic(), config.getNebulaHost(), config.getNebulaPort(),
                config.getNebulaSpace(), config.getWindowSeconds(), config.getMaxBufferedSpans(),
                parser.getClass().getSimpleName(), processor.getClass().getSimpleName(),
                buffer.getClass().getSimpleName(), usedMb, maxMb
        );
    }

    private void run() throws IOException {
        HttpServer healthServer = startHealthServer(config.getHealthPort());
        KafkaConsumer<String, byte[]> consumer = new KafkaConsumer<>(buildKafkaProperties(config));
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            running.set(false);
            consumer.wakeup();
        }, "lite-topology-shutdown"));

        try {
            openWriterWithRetry();
            if (!running.get()) {
                return;
            }
            consumer.subscribe(Collections.singletonList(config.getKafkaTopic()));
            log.info("Lite topology processor started: topic={}, group={}, nebula={}:{}/{}",
                    config.getKafkaTopic(), config.getKafkaGroupId(),
                    config.getNebulaHost(), config.getNebulaPort(), config.getNebulaSpace());
            consumeLoop(consumer);
        } catch (WakeupException expected) {
            if (running.get()) {
                throw expected;
            }
        } finally {
            flushSafely();
            closeQuietly(consumer);
            writer.close();
            healthServer.stop(0);
            log.info("Lite topology processor stopped");
        }
    }

    private void consumeLoop(KafkaConsumer<String, byte[]> consumer) {
        Duration pollTimeout = Duration.ofMillis(config.getPollTimeoutMs());
        while (running.get()) {
            ConsumerRecords<String, byte[]> records = consumer.poll(pollTimeout);
            for (ConsumerRecord<String, byte[]> record : records) {
                Span span = parser.parse(record.value());
                if (span != null) {
                    buffer.add(span);
                }
            }
            if (buffer.shouldFlush()) {
                flushSafely();
                consumer.commitSync();
            }
        }
    }

    private void openWriterWithRetry() {
        long backoffMs = INITIAL_BACKOFF_MS;
        while (running.get()) {
            try {
                writer.open();
                return;
            } catch (Exception e) {
                log.warn("NebulaGraph connect failed, retrying in {}ms: {}", backoffMs, e.getMessage());
                try {
                    Thread.sleep(backoffMs);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    return;
                }
                backoffMs = Math.min(backoffMs * 2, MAX_BACKOFF_MS);
            }
        }
    }

    private void flushSafely() {
        if (buffer.size() == 0) {
            return;
        }
        Map<String, List<Span>> spansByTraceId = buffer.drain();
        try {
            for (WindowApplicationDataModel appWindow : processor.processApplicationTopology(spansByTraceId)) {
                writer.writeApplicationWindow(appWindow);
            }
            for (WindowApiEndpointModel apiWindow : processor.processApiEndpointTopology(spansByTraceId)) {
                writer.writeApiEndpointWindow(apiWindow);
            }
        } catch (Exception e) {
            log.error("Failed to flush topology window to NebulaGraph", e);
        }
    }

    private static Properties buildKafkaProperties(LiteTopologyConfig config) {
        Properties props = new Properties();
        props.setProperty(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, config.getKafkaBootstrapServers());
        props.setProperty(ConsumerConfig.GROUP_ID_CONFIG, config.getKafkaGroupId());
        props.setProperty(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, config.getKafkaAutoOffsetReset());
        props.setProperty(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, "false");
        props.setProperty(ConsumerConfig.MAX_POLL_RECORDS_CONFIG, "500");
        props.setProperty(ConsumerConfig.FETCH_MAX_BYTES_CONFIG, "2097152");
        props.setProperty(ConsumerConfig.MAX_PARTITION_FETCH_BYTES_CONFIG, "1048576");
        props.setProperty(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName());
        props.setProperty(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, ByteArrayDeserializer.class.getName());
        return props;
    }

    private static HttpServer startHealthServer(int port) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        byte[] ok = "ok".getBytes(StandardCharsets.UTF_8);
        server.createContext("/healthz", exchange -> {
            exchange.getResponseHeaders().set("Content-Type", "text/plain; charset=utf-8");
            exchange.sendResponseHeaders(200, ok.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(ok);
            }
        });
        server.setExecutor(null);
        server.start();
        return server;
    }

    private static void closeQuietly(KafkaConsumer<String, byte[]> consumer) {
        try {
            consumer.close(Duration.ofSeconds(5));
        } catch (Exception e) {
            log.warn("Error closing KafkaConsumer: {}", e.getMessage());
        }
    }
}
