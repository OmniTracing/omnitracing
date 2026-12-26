package io.omnitracing.flink.jaeger.trace.processor.core;

import com.alibaba.fastjson.JSON;
import com.google.protobuf.Message;
import com.google.protobuf.util.JsonFormat;
import io.jaegertracing.api_v2.Model;
import io.omnitracing.flink.jaeger.trace.processor.model.jaeger.Span;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.io.Serializable;

/**
 * Pure Jaeger Protobuf-to-Span parser shared by both Flink and Lite runtimes.
 */
@Slf4j
public class JaegerSpanParser implements Serializable {

    private static final long serialVersionUID = 1L;
    private static final String SERVICE_NAMESPACE_KEY = "service.namespace";

    public Span parse(byte[] message) {
        if (message == null || message.length == 0) {
            return null;
        }
        try {
            Model.Span protoSpan = Model.Span.parseFrom(message);
            if (!isValid(protoSpan)) {
                return null;
            }
            String namespace = findNamespace(protoSpan);
            if (namespace == null) {
                return null;
            }
            String spanJsonStr = toJson(protoSpan);
            Span jaegerSpan = JSON.parseObject(spanJsonStr, Span.class);
            if (jaegerSpan == null) {
                return null;
            }
            jaegerSpan.setNamespace(namespace);
            return jaegerSpan;
        } catch (Exception e) {
            log.error("Failed to parse Jaeger protobuf span", e);
            return null;
        }
    }

    public String findNamespace(Model.Span span) {
        if (span == null || !span.hasProcess()) {
            return null;
        }
        for (Model.KeyValue keyValue : span.getProcess().getTagsList()) {
            if (SERVICE_NAMESPACE_KEY.equals(keyValue.getKey())) {
                return keyValue.getVStr();
            }
        }
        return null;
    }

    public boolean isValid(Model.Span span) {
        return span != null
                && span.getTraceId() != null
                && !span.getTraceId().isEmpty()
                && span.hasProcess()
                && span.getTagsList() != null;
    }

    public static String toJson(Message sourceMessage) throws IOException {
        return JsonFormat.printer().print(sourceMessage);
    }
}
