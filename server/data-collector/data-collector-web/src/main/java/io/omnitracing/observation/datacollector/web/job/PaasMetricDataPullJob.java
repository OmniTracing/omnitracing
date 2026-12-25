package io.omnitracing.observation.datacollector.web.job;

import io.omnitracing.common.util.DateUtil;
import io.omnitracing.observation.datacollector.web.common.enums.CacheKey;
import io.omnitracing.observation.datacollector.web.common.enums.WebRequestContextEnum;
import io.omnitracing.observation.datacollector.web.config.WebRequestContext;
import io.omnitracing.observation.datacollector.web.dto.CommonRequestBO;
import io.omnitracing.observation.datacollector.web.dto.PullPaasMetricRetryDTO;
import io.omnitracing.observation.datacollector.web.service.PullPaasMetricService;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.time.DateUtils;
import org.redisson.api.RBucket;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Calendar;
import java.util.Date;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * PaaS 指标拉取核心任务执行器
 */
@Slf4j
@Component
public class PaasMetricDataPullJob {

    /**
     * 拉取消息开始时间、结束时间时间间隔，单位秒
     * 理论上只能拉取到上一分钟的数据，如当前是10分，则拉取8~10分的数据
     */
    @Value("${paas.metric.pull.job.time.gap:120}")
    private Integer gap;

    /**
     * 是否启用任务
     */
    @Value("${paas.metric.pull.job.enable:true}")
    private boolean enable;

    @Autowired
    private PullPaasMetricService pullPaasMetricService;

    @Autowired
    private RedissonClient redisson;

    /**
     * 默认执行单分片任务
     */
    public void execute() {
        execute(0, 1);
    }

    /**
     * 指定分片执行任务
     *
     * @param shardIndex 当前分片索引 (0-based)
     * @param shardTotal 分片总数
     */
    public void execute(int shardIndex, int shardTotal) {
        if (!enable) {
            log.info("PaasMetricDataPullJob is disabled");
            return;
        }

        // 分布式锁防重保护：同一时刻同一分片仅由一个节点执行
        String lockKey = String.format("omni:paas:pull:lock:%d:%d", shardIndex, shardTotal);
        RLock lock = redisson.getLock(lockKey);
        boolean acquired = false;
        try {
            // 尝试获取锁，最多等待 3 秒，锁定 55 秒自动释放（对应 60 秒调度周期）
            acquired = lock.tryLock(3, 55, TimeUnit.SECONDS);
            if (!acquired) {
                log.info("PaasMetricDataPullJob shard {}/{} is being executed by another instance, skipped", shardIndex, shardTotal);
                return;
            }

            // trace 上下文
            CommonRequestBO request = new CommonRequestBO(UUID.randomUUID().toString());
            WebRequestContext.set(WebRequestContextEnum.COMMON_REQUEST, request);

            long taskId = 1L; // 基础任务标识
            // 当前时间
            Date now = new Date();
            Date starTime = DateUtils.addSeconds(now, -gap);
            Calendar starTimeCal = Calendar.getInstance();
            starTimeCal.setTime(starTime);
            starTimeCal.set(Calendar.SECOND, 0);
            starTimeCal.set(Calendar.MILLISECOND, 0);
            starTime = starTimeCal.getTime();

            log.info("PaasMetricDataPullJob start, shardIndex:{}, shardTotal:{}, startTime:{}, endTime:{}", shardIndex, shardTotal, starTime, now);

            // 上次成功时间，从 REDIS 拉取
            RBucket<String> bucket = redisson.getBucket(CacheKey.PAAS_METRIC_LAST_SUCCESS_TIME.format(String.valueOf(taskId), String.valueOf(shardIndex), String.valueOf(shardTotal)));

            // 任务历史断点回溯补偿
            this.taskRetry(bucket, starTime, shardIndex, shardTotal, taskId);

            // 处理当前拉取任务
            PullPaasMetricRetryDTO retryDTO = new PullPaasMetricRetryDTO()
                    .setTaskId(taskId)
                    .setShardIndex(shardIndex)
                    .setShardTotal(shardTotal)
                    .setStartTime(starTime)
                    .setEndTime(now);

            try {
                pullPaasMetricService.pullPaasMetric(retryDTO);
            } catch (Exception e) {
                log.warn("PaasMetricDataPullJob pull failed, submitting retry: {}", e.getMessage());
                String bizId = getRedoBizId(taskId, shardIndex, shardTotal, retryDTO);
                pullPaasMetricService.retryPullPaasMetric(bizId, retryDTO);
            }

            // 清空 trace 上下文
            WebRequestContext.set(WebRequestContextEnum.COMMON_REQUEST, null);
            log.info("PaasMetricDataPullJob end, shardIndex:{}, shardTotal:{}, startTime:{}, endTime:{}", shardIndex, shardTotal, starTime, now);

            // 记录当前成功时间，2小时过期
            bucket.set(DateUtil.formatDate(now), 2, TimeUnit.HOURS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.warn("PaasMetricDataPullJob interrupted for shard {}/{}", shardIndex, shardTotal);
        } finally {
            if (acquired && lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }

    /**
     * 历史异常时间区间补偿
     */
    private void taskRetry(RBucket<String> bucket, Date starTime, int shardIndex, int shardTotal, long taskId) {
        String dateStr = bucket.get();
        if (StringUtils.isBlank(dateStr)) {
            return;
        }
        Date lastTime = DateUtil.parseDateTime(dateStr);
        Calendar lastTimeCal = Calendar.getInstance();
        lastTimeCal.setTime(lastTime);
        lastTimeCal.set(Calendar.SECOND, 0);
        lastTimeCal.set(Calendar.MILLISECOND, 0);
        lastTime = lastTimeCal.getTime();

        // 上次成功时间小于本次开始时间，说明服务中断或异常导致时间空窗，进行自动区间补偿
        if (lastTime.getTime() < starTime.getTime()) {
            log.info("PaasMetricDataPullJob compensating missed windows from {} to {}", lastTime, starTime);
            while (lastTime.getTime() < starTime.getTime()) {
                Date nextTime = DateUtils.addSeconds(lastTime, gap);
                PullPaasMetricRetryDTO retryDTO = new PullPaasMetricRetryDTO()
                        .setTaskId(taskId)
                        .setShardIndex(shardIndex)
                        .setShardTotal(shardTotal)
                        .setStartTime(lastTime)
                        .setEndTime(nextTime);

                String bizId = getRedoBizId(taskId, shardIndex, shardTotal, retryDTO);
                pullPaasMetricService.retryPullPaasMetric(bizId, retryDTO);
                lastTime = nextTime;
            }
        }
    }

    private static String getRedoBizId(long taskId, int shardIndex, int shardTotal, PullPaasMetricRetryDTO retryDTO) {
        return String.format("%s_%s_%s_%s", taskId, shardIndex, shardTotal, DateUtil.formatDateByPattern(retryDTO.getStartTime(), DateUtil.DATE_PATTERN_YYYYMMDD_HHMMSS));
    }
}
