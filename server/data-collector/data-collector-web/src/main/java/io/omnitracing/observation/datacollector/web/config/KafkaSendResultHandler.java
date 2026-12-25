package io.omnitracing.observation.datacollector.web.config;

import com.alibaba.fastjson.JSON;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.springframework.kafka.support.ProducerListener;

/**
 * kafka消息发送回调处理
 */
@Slf4j
public class KafkaSendResultHandler implements ProducerListener<Object, Object> {

    @Override
    public void onError(ProducerRecord<Object, Object> producerRecord, RecordMetadata recordMetadata, Exception exception) {
        Object value = producerRecord != null ? producerRecord.value() : null;
        log.error("Kafka send fail dto:{}, error:{}", JSON.toJSONString(value), exception);
    }
}
