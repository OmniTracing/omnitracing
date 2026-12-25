package io.omnitracing.observation.ai.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import javax.annotation.Resource;
import java.util.concurrent.ThreadPoolExecutor;

/**
 * Dify workflow 结构化结论专用线程池配置。
 *
 * <p>与 {@link DiagnosisThreadPoolConfig#diagnosisAgentRunner()} 完全独立,
 * 避免 workflow 阻塞调用影响主诊断链路的线程资源。
 * 采用 AbortPolicy：队列满时抛出 RejectedExecutionException,
 * 由 triggerAsync 捕获并记录日志，避免静默丢失任务。</p>
 *
 * @since M2.2
 */
@Slf4j
@Configuration
public class WorkflowExecutorConfig {

    @Resource
    private DiagnosisAppConfig diagnosisAppConfig;

    @Bean("diagnosis-workflow-runner")
    public ThreadPoolTaskExecutor diagnosisWorkflowRunner() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(diagnosisAppConfig.getWorkflowAsyncCorePoolSize());
        executor.setMaxPoolSize(diagnosisAppConfig.getWorkflowAsyncMaxPoolSize());
        executor.setQueueCapacity(diagnosisAppConfig.getWorkflowAsyncQueueCapacity());
        executor.setThreadNamePrefix("diagnosis-workflow-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.AbortPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(60);
        executor.initialize();
        log.info("[thread-pool] diagnosis-workflow-runner initialized, core=2, max=4, queue=50");
        return executor;
    }
}
