package io.omnitracing.flink.jaeger.trace.processor.config;

import io.omnitracing.flink.jaeger.trace.processor.core.JaegerSpanParser;
import io.omnitracing.flink.jaeger.trace.processor.model.jaeger.Span;
import org.apache.flink.api.common.typeinfo.TypeInformation;
import org.apache.flink.connector.kafka.source.reader.deserializer.KafkaRecordDeserializationSchema;
import org.apache.flink.util.Collector;
import org.apache.kafka.clients.consumer.ConsumerRecord;

import java.io.IOException;

/**
 * Flink 1.20 KafkaSource deserializer delegating to the shared {@link JaegerSpanParser}.
 */
public class JaegerProtocolParseDeserializer implements KafkaRecordDeserializationSchema<Span> {

    private static final long serialVersionUID = 1L;
    private transient JaegerSpanParser parser = new JaegerSpanParser();

    private JaegerSpanParser getParser() {
        if (parser == null) {
            parser = new JaegerSpanParser();
        }
        return parser;
    }

    @Override
    public void deserialize(ConsumerRecord<byte[], byte[]> record, Collector<Span> out) throws IOException {
        if (record == null || record.value() == null) {
            return;
        }
        Span span = getParser().parse(record.value());
        if (span != null) {
            out.collect(span);
        }
    }

    @Override
    public TypeInformation<Span> getProducedType() {
        return TypeInformation.of(Span.class);
    }
}
