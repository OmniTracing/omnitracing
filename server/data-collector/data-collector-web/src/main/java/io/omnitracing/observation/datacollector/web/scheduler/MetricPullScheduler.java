package io.omnitracing.observation.datacollector.web.scheduler;

import io.omnitracing.observation.datacollector.web.job.PaasMetricDataPullJob;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * PaaS 指标拉取轻量调度器骨架
 * <p>
 * 默认每分钟执行一次。支持单实例独立调度与基于分片索引的环境变量配置。
 * 后续企业级高可扩展分片与动态容灾设计将在此骨架上进一步演进。
 */
@Slf4j
@Component
public class MetricPullScheduler {

    @Autowired
    private PaasMetricDataPullJob paasMetricDataPullJob;

    /**
     * 当前节点分片索引（默认 0）
     */
    @Value("${omni.collector.scheduler.shard-index:0}")
    private int shardIndex;

    /**
     * 分片总数（默认 1）
     */
    @Value("${omni.collector.scheduler.shard-total:1}")
    private int shardTotal;

    /**
     * 周期性定时触发
     */
    @Scheduled(cron = "${omni.collector.scheduler.cron:0 */1 * * * ?}")
    public void schedulePull() {
        log.info("Triggering scheduled PaaS metric pull: shard {}/{}", shardIndex, shardTotal);
        try {
            paasMetricDataPullJob.execute(shardIndex, shardTotal);
        } catch (Exception e) {
            log.error("Error during scheduled PaaS metric pull: {}", e.getMessage(), e);
        }
    }
}
