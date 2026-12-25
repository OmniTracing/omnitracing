package io.omnitracing.observation.core.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;

/**
 * 业务 API 工作线程池配置。
 *
 * <p>用于承载会同步访问 Redis/ES/Prometheus 的接口（metric/trace 等），把它们从
 * Reactor event-loop 上卸载下来，避免拖垮 health 等其他接口。
 */
@Configuration
public class SchedulerConfig {

    /** 线程上限 */
    @Value("${api.worker.scheduler.thread-cap:200}")
    private int threadCap;

    /** 排队任务上限 */
    @Value("${api.worker.scheduler.queued-task-cap:100000}")
    private int queuedTaskCap;

    /** 空闲线程回收时间 */
    @Value("${api.worker.scheduler.ttl-seconds:60}")
    private int ttlSeconds;

    @Bean(name = "apiWorkerScheduler", destroyMethod = "dispose")
    public Scheduler apiWorkerScheduler() {
        return Schedulers.newBoundedElastic(threadCap, queuedTaskCap, "api-worker-", ttlSeconds, true);
    }
}
