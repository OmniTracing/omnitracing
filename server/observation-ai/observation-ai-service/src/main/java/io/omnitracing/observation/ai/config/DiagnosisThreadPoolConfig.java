package io.omnitracing.observation.ai.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.ThreadPoolExecutor;

/**
 * diagnosis-agent-runner 线程池配置。
 *
 * <p>核心 4 / 最大 8 / 队列 200(可 Apollo 调);拒绝策略自定义:
 * 队列满时由调用方处理 —— 但 AgentRuntimeService 用 submitAsync 提交,
 * 拒绝时会抛 RejectedExecutionException,submitAsync 内部 catch 后把 task 置
 * {@code rejected} + session 置 {@code failed}。</p>
 *
 * @since M1.6 (Story 135358488 模块 F)
 */
@Slf4j
@Configuration
public class DiagnosisThreadPoolConfig {

    private final DiagnosisAppConfig config;

    public DiagnosisThreadPoolConfig(DiagnosisAppConfig config) {
        this.config = config;
    }

    @Bean("diagnosis-agent-runner")
    public ThreadPoolTaskExecutor diagnosisAgentRunner() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(config.getThreadPoolCore());
        executor.setMaxPoolSize(config.getThreadPoolMax());
        executor.setQueueCapacity(config.getThreadPoolQueue());
        executor.setThreadNamePrefix("diagnosis-agent-");
        // 队列满直接拒绝(由 submitAsync 捕获并标记 task=REJECTED)
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.AbortPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.initialize();
        log.info("[thread-pool] diagnosis-agent-runner initialized, core={}, max={}, queue={}",
                config.getThreadPoolCore(), config.getThreadPoolMax(), config.getThreadPoolQueue());
        return executor;
    }
}
