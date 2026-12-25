package io.omnitracing.alerthub.config;

import io.opentelemetry.api.GlobalOpenTelemetry;
import io.opentelemetry.api.OpenTelemetry;
import io.opentelemetry.api.metrics.DoubleHistogram;
import io.opentelemetry.api.metrics.LongCounter;
import io.opentelemetry.api.metrics.Meter;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * @create 2024/6/28 11:15
 */
@Configuration
public class OpenTelemetryMeterConfig {


    private final static String ALERT_SERVICE_COUNTER = "alerthub.service.error.counter";

    private final static String ALERT_NOTIFY_COUNTER = "alerthub.service.notify.counter";

    private final static String ALERT_NOTIFY_HISTOGRAM = "alerthub.service.notify.histogram";

    private final static String ALERT_RETRY_QUEUE_COUNTER = "alerthub.service.retry.queue.counter";

    @Bean
    @ConditionalOnMissingBean(OpenTelemetry.class)
    public OpenTelemetry openTelemetry() {
        return GlobalOpenTelemetry.get();
    }


    @Bean("alertRetryQueueCounter")
    public LongCounter alertRetryQueueCounter(OpenTelemetry openTelemetry) {
        Meter alertRetryQueueCounter = openTelemetry.getMeter(ALERT_RETRY_QUEUE_COUNTER);
        return alertRetryQueueCounter.counterBuilder(ALERT_RETRY_QUEUE_COUNTER)
                .setUnit("s")
                .setDescription("alert retry queue counter")
                .build();
    }

    @Bean("alertNotifyCounter")
    public LongCounter alertNotifyCounter(OpenTelemetry openTelemetry) {
        Meter counterMeter = openTelemetry.getMeter(ALERT_NOTIFY_COUNTER);
        return counterMeter.counterBuilder(ALERT_NOTIFY_COUNTER)
                .setUnit("s")
                .setDescription("alert notify counter")
                .build();
    }


    @Bean("alertServiceCounter")
    public LongCounter alertServiceCounter(OpenTelemetry openTelemetry) {
        Meter counterMeter = openTelemetry.getMeter(ALERT_SERVICE_COUNTER);
        return counterMeter.counterBuilder(ALERT_SERVICE_COUNTER)
                .setUnit("s")
                .setDescription("alert service count")
                .build();
    }

}
