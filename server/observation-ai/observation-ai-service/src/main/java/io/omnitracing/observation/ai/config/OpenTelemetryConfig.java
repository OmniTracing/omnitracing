package io.omnitracing.observation.ai.config;

import io.opentelemetry.api.GlobalOpenTelemetry;
import io.opentelemetry.api.OpenTelemetry;
import io.opentelemetry.api.metrics.DoubleHistogram;
import io.opentelemetry.api.metrics.LongCounter;
import io.opentelemetry.api.metrics.Meter;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * @date 2026/8/3
 * @description 可观测-埋点上报配置
 */
@Configuration
public class OpenTelemetryConfig {

    private final static String OBSERVATION_AGENT_EVENT_COUNTER = "observation.agent.event.count";
    private final static String OBSERVATION_AGENT_CHAT_DURATION = "observation.agent.chat.duration";

    @Bean
    @ConditionalOnMissingBean(OpenTelemetry.class)
    public OpenTelemetry openTelemetry() {
        return GlobalOpenTelemetry.get();
    }

    /**
     * agent 统一事件计数器。
     * 通过 event 标签区分 request_in / trigger / handler_block / chat_start / chat_done / chat_failed。
     *
     * @param openTelemetry
     * @return
     */
    @Bean("agentEventCounter")
    public LongCounter agentEventCounter(OpenTelemetry openTelemetry) {
        Meter meter = openTelemetry.getMeter(OBSERVATION_AGENT_EVENT_COUNTER);
        return meter.counterBuilder(OBSERVATION_AGENT_EVENT_COUNTER)
                .setUnit("{event}")
                .setDescription("observation agent unified event counter")
                .build();
    }

    /**
     * agent 对话耗时分布直方图
     *
     * @param openTelemetry
     * @return
     */
    @Bean("agentChatDuration")
    public DoubleHistogram agentChatDuration(OpenTelemetry openTelemetry) {
        Meter meter = openTelemetry.getMeter(OBSERVATION_AGENT_CHAT_DURATION);
        return meter.histogramBuilder(OBSERVATION_AGENT_CHAT_DURATION)
                .setUnit("s")
                .setDescription("observation agent chat duration distribution")
                .build();
    }
}