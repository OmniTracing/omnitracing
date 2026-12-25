package io.omnitracing.flink.jaeger.trace.processor.config;

import com.alibaba.fastjson.JSON;
import com.google.protobuf.Message;
import com.google.protobuf.util.JsonFormat;
import io.omnitracing.flink.jaeger.trace.processor.model.jaeger.ReportTraceId;
import io.omnitracing.flink.jaeger.trace.processor.model.jaeger.Span;
import io.jaegertracing.api_v2.Model;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.flink.api.common.typeinfo.TypeInformation;
import org.apache.flink.streaming.util.serialization.KeyedDeserializationSchema;

import java.io.IOException;
import java.util.Objects;

/**
 * @create 2025/7/15 11:25
 * @description TODO
 */
@Slf4j
public class JaegerProtocolParseTraceIdDeserializer implements KeyedDeserializationSchema<ReportTraceId> {
    @Override
    public TypeInformation<ReportTraceId> getProducedType() {
        return TypeInformation.of(ReportTraceId.class);
    }

    @Override
    public ReportTraceId deserialize(byte[] messageKey, byte[] message, String topic, int partition, long offset) throws IOException {
        try {
            Model.Span span = Model.Span.parseFrom(message);
            if (Objects.isNull(span)){
                return null;
            }

            if (span.getTraceId().isEmpty()) {
                return null;
            }

            boolean isValid = checkSpanDataIsValid(span);
            String namespace = findTagValue("service.namespace",span);
            if (isValid && namespace != null) {
                boolean report = true;
                String spanJsonStr = toJson(span);
                Span jaegerSpan = JSON.parseObject(spanJsonStr, Span.class);
                if (CollectionUtils.isNotEmpty(jaegerSpan.getTags())
                        && jaegerSpan.getTags().stream().anyMatch(tag -> "retroactive.sampled.policy".equals(tag.getKey()))){
                    report = false;
                }

                ReportTraceId reportTraceId = new ReportTraceId();
                reportTraceId.setTraceId(jaegerSpan.getTraceId());
                reportTraceId.setReport(report);
                return reportTraceId;
            }
        } catch (Exception e) {
            log.error("parse error:", e);
        }
        return null;
    }


    public String findTagValue(String tagName, Model.Span span) {
        for (Model.KeyValue keyValue : span.getProcess().getTagsList()) {
            if (keyValue.getKey().equals(tagName)) {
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
    public boolean isEndOfStream(ReportTraceId span) {
        return false;
    }


    public static String toJson(Message sourceMessage)
            throws IOException {
        return JsonFormat.printer().print(sourceMessage);
    }
}
