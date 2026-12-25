package io.omnitracing.flink.jaeger.trace.processor.config;

import com.alibaba.fastjson.JSON;
import com.google.protobuf.Message;
import com.google.protobuf.util.JsonFormat;
import io.omnitracing.flink.jaeger.trace.processor.model.jaeger.Span;
import io.jaegertracing.api_v2.Model;
import lombok.extern.slf4j.Slf4j;
import org.apache.flink.api.common.typeinfo.TypeInformation;
import org.apache.flink.streaming.util.serialization.KeyedDeserializationSchema;

import java.io.IOException;

/**
 * @create 2024/12/30 16:36
 * @description jaeger协议转换处理器
 */
@Slf4j
public class JaegerProtocolParseDeserializer implements KeyedDeserializationSchema<Span> {

    @Override
    public TypeInformation<Span> getProducedType() {
        return TypeInformation.of(Span.class);
    }

    @Override
    public Span deserialize(byte[] messageKey, byte[] message, String topic, int partition, long offset) throws IOException {
        try {
            Model.Span span = Model.Span.parseFrom(message);
            boolean isValid = checkSpanDataIsValid(span);
            String namespace = findNameSpace(span);
            if (isValid && namespace != null) {
                String spanJsonStr = toJson(span);
                Span jaegerSpan = JSON.parseObject(spanJsonStr, Span.class);
                jaegerSpan.setNamespace(namespace);
                return jaegerSpan;
            }
        } catch (Exception e) {
            log.error("parse error:", e);
        }
        return null;
    }


    public String findNameSpace(Model.Span span) {
        for (Model.KeyValue keyValue : span.getProcess().getTagsList()) {
            if (keyValue.getKey().equals("service.namespace")) {
                return keyValue.getVStr();
            }
        }
        return null;
    }

    /**
     * 需要过滤掉部分不合法的span数据
     *
     * @param span
     * @return
     */
    public boolean checkSpanDataIsValid(Model.Span span) throws IOException {
        //不合法的数据提前过滤
        if (span.getTraceId() == null) {
            return false;
        }
        if (span.getProcess() == null) {
            return false;
        }
        if (span.getTagsList() == null) {
            return false;
        }
        return true;
    }

    @Override
    public boolean isEndOfStream(Span span) {
        return false;
    }


    public static String toJson(Message sourceMessage)
            throws IOException {
        return JsonFormat.printer().print(sourceMessage);
    }

}
