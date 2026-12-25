package io.omnitracing.observation.ai.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.AsyncConfigurer;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;

/**
 * AI 异步线程池配置，参数通过 Apollo 配置中心下发。
 *
 * <p>Apollo 配置项：</p>
 * <ul>
 *   <li>{@code ai.async.core-pool-size}：核心线程数，默认 20</li>
 *   <li>{@code ai.async.max-pool-size}：最大线程数，默认 36</li>
 *   <li>{@code ai.async.queue-capacity}：队列容量，默认 128</li>
 *   <li>{@code ai.async.shutdown-seconds}：关闭等待秒数，默认 60</li>
 * </ul>
 *
 * @date 2026/6/29
 */
@Slf4j
@Configuration
public class AsyncConfig implements AsyncConfigurer {

    private final DiagnosisAppConfig config;

    public AsyncConfig(DiagnosisAppConfig config) {
        this.config = config;
    }

    @Bean(name = "aiTaskExecutor")
    public Executor aiTaskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(config.getAiAsyncCorePoolSize());
        executor.setMaxPoolSize(config.getAiAsyncMaxPoolSize());
        executor.setQueueCapacity(config.getAiAsyncQueueCapacity());
        executor.setThreadNamePrefix("ai-async-");
        executor.setAwaitTerminationSeconds(config.getAiAsyncShutdownSeconds());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.initialize();
        log.info("[thread-pool] aiTaskExecutor initialized, core={}, max={}, queue={}",
                config.getAiAsyncCorePoolSize(), config.getAiAsyncMaxPoolSize(), config.getAiAsyncQueueCapacity());
        return executor;
    }

    @Override
    public Executor getAsyncExecutor() {
        return aiTaskExecutor();
    }
}
