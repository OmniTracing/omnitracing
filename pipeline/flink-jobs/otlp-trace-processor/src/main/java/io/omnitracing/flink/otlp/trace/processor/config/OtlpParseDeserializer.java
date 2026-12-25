package io.omnitracing.flink.otlp.trace.processor.config;

import com.alibaba.fastjson.JSON;
import com.google.protobuf.Message;
import com.google.protobuf.util.JsonFormat;
import io.omnitracing.flink.otlp.trace.processor.model.otlp.OtlpData;
import io.opentelemetry.proto.collector.trace.v1.ExportTraceServiceRequest;
import io.opentelemetry.proto.logs.v1.LogRecord;
import lombok.extern.slf4j.Slf4j;
import org.apache.flink.api.common.typeinfo.TypeInformation;
import org.apache.flink.streaming.util.serialization.KeyedDeserializationSchema;

import java.io.IOException;

/**
 * @create 2024/12/30 16:36
 * @description
 */
@Slf4j
public class OtlpParseDeserializer implements KeyedDeserializationSchema<OtlpData> {

    @Override
    public TypeInformation<OtlpData> getProducedType() {
        return TypeInformation.of(OtlpData.class);
    }

    @Override
    public OtlpData deserialize(byte[] messageKey, byte[] message, String topic, int partition, long offset) throws IOException {
        try {
            ExportTraceServiceRequest exportTraceServiceRequest = ExportTraceServiceRequest.parseFrom(message);
            String jsonStr = toJson(exportTraceServiceRequest);
            return JSON.parseObject(jsonStr, OtlpData.class);
        } catch (Exception e) {
            log.error("parse error:", e);
        }
        return null;
    }

    public static String toJson(Message sourceMessage)
            throws IOException {
        return JsonFormat.printer().print(sourceMessage);
    }

    @Override
    public boolean isEndOfStream(OtlpData otlpData) {
        return false;
    }
}
