package io.omnitracing.alerthub.config;

import lombok.Data;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;
import java.util.concurrent.ThreadPoolExecutor;

/**
 * 异步线程池配置
 *
 * @create 2024/2/20 16:55
 */
@Data
@Configuration
public class AlertNotifyThreadPoolConfig {

    /**
     * 核心线程数（默认线程数）
     */
    @Value("${alert.notify.pool.coreSize:10}")
    private int corePoolSize = 10;
    /**
     * 最大线程数
     */
    @Value("${alert.notify.pool.maxSize:50}")
    private int maxPoolSize = 50;

    /**
     * 允许线程空闲时间（单位：默认为秒）
     */
    @Value("${alert.notify.pool.keepAlive:60}")
    private int keepAliveTime = 60;

    /**
     * 缓冲队列数
     */
    @Value("${alert.notify.pool.queueSize:200}")
    private int queueCapacity = 200;

    /**
     * 线程池名前缀
     */
    private static final String THREAD_NAME_PREFIX = "Alert-Notify-";

    @Bean("alertNotifyExecutor")
    public Executor alertNotifyExecutor() {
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
