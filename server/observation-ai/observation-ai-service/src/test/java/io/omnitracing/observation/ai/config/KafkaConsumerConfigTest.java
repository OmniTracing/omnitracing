package io.omnitracing.observation.ai.config;

import org.junit.jupiter.api.Test;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.util.backoff.FixedBackOff;

import static org.junit.jupiter.api.Assertions.assertEquals;

class KafkaConsumerConfigTest {

    @Test
    void retriesTwiceWithFiveSecondInterval() {
        DefaultErrorHandler errorHandler = new KafkaConsumerConfig().kafkaErrorHandler();
        Object failureTracker = ReflectionTestUtils.getField(errorHandler, "failureTracker");
        FixedBackOff backOff = (FixedBackOff) ReflectionTestUtils.getField(failureTracker, "backOff");

        assertEquals(5_000L, backOff.getInterval());
        assertEquals(2L, backOff.getMaxAttempts());
    }
}
