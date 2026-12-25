package io.omnitracing.observation.ai.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

/**
 * Kafka 消费失败处理配置。
 */
@Configuration
public class KafkaConsumerConfig {

    private static final long RETRY_INTERVAL_MILLIS = 5_000L;
    private static final long MAX_RETRY_ATTEMPTS = 2L;

    /**
     * 首次消费失败后最多重试 2 次，每次间隔 5 秒。
     */
    @Bean
    public DefaultErrorHandler kafkaErrorHandler() {
        return new DefaultErrorHandler(
                new FixedBackOff(RETRY_INTERVAL_MILLIS, MAX_RETRY_ATTEMPTS));
    }
}
