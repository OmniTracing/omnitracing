package io.omnitracing.observation.datacollector.web.config;

import org.apache.kafka.common.TopicPartition;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.KafkaException;
import org.springframework.kafka.listener.ConsumerAwareListenerErrorHandler;
import org.springframework.kafka.listener.KafkaListenerErrorHandler;
import org.springframework.kafka.support.KafkaHeaders;
import org.springframework.kafka.support.ProducerListener;
import org.springframework.messaging.MessageHeaders;

/**
 * kafka 配置
 * @create 2024/12/16 19:54
 */
@Configuration
public class KafkaConfig {

    /**
     * 发送者监听器
     */
    @Bean
    public ProducerListener<Object, Object> kafkaProducerListener() {
        return new KafkaSendResultHandler();
    }

    /**
     * 重试
     * @return
     */
    @Bean("retryKafkaListenerErrorHandle")
    public KafkaListenerErrorHandler retryKafkaListenerErrorHandle() {
        return (ConsumerAwareListenerErrorHandler) (message, exception, consumer) -> {
            MessageHeaders headers = message.getHeaders();
            String topic = headers.get(KafkaHeaders.RECEIVED_TOPIC, String.class);
            Integer partitionId = headers.get(KafkaHeaders.RECEIVED_PARTITION_ID, Integer.class);
            Long offset = headers.get(KafkaHeaders.OFFSET, Long.class);
            consumer.seek(new TopicPartition(topic, partitionId), offset);
            throw new KafkaException("Seek to current after exception", exception);
        };
    }
}

