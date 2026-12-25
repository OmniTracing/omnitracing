package io.omnitracing.observation.datacollector.web.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;
import java.util.concurrent.ThreadPoolExecutor;

/**
 * @create 2026/4/2 16:54
 */
@Configuration
public class AsyncThreadPoolConfig {

    /**
     * 核心线程数（默认线程数）
     */
    @Value("${async.pool.coreSize:10}")
    private int corePoolSize = 10;
    /**
     * 最大线程数
     */
    @Value("${async.pool.maxSize:50}")
    private int maxPoolSize = 50;

    /**
     * 允许线程空闲时间（单位：默认为秒）
     */
    @Value("${async.pool.keepAlive:60}")
    private int keepAliveTime = 60;

    /**
     * 缓冲队列数
     */
    @Value("${async.pool.queueSize:200}")
    private int queueCapacity = 200;

    /**
     * 线程池名前缀
     */
    private static final String THREAD_NAME_PREFIX = "Async-Service-";

    @Bean("asyncTaskExecutor")
    public Executor taskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(corePoolSize);
        executor.setMaxPoolSize(maxPoolSize);
        executor.setQueueCapacity(queueCapacity);
        executor.setKeepAliveSeconds(keepAliveTime);
        executor.setThreadNamePrefix(THREAD_NAME_PREFIX);
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        return executor;
    }

}


