package io.omnitracing.alerthub.service.impl;

import com.alibaba.fastjson.JSON;
import io.omnitracing.alerthub.async.EventBus;
import io.omnitracing.alerthub.async.event.AlertRetryDelayEvent;
import io.omnitracing.alerthub.async.event.NotifyUpgradeDelayEvent;
import io.omnitracing.alerthub.common.bo.req.DelayMessageReqBO;
import io.omnitracing.alerthub.common.constants.AlertMetricsConstants;
import io.omnitracing.alerthub.common.enums.DelayMessageTypeEnum;
import io.omnitracing.alerthub.service.DelayMessageService;
import io.micrometer.core.instrument.Counter;
import io.opentelemetry.api.common.AttributeKey;
import io.opentelemetry.api.common.Attributes;
import io.opentelemetry.api.common.AttributesBuilder;
import io.opentelemetry.api.metrics.LongCounter;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RBlockingQueue;
import org.redisson.api.RDelayedQueue;
import org.redisson.api.RedissonClient;
import org.redisson.codec.JsonJacksonCodec;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/**
 * @create 2024/1/17 17:53
 * @description 底层是基于Redis的ZSet存储消息，无过期时间，服务重启后延迟消息不会丢失
 */
@Service
@Slf4j
public class DelayMessageServiceImpl implements DelayMessageService, InitializingBean {

    @Resource
    private RedissonClient redisson;
    @Autowired
    private EventBus eventBus;
    @Autowired
    @Qualifier("alertRetryQueueCounter")
    private LongCounter alertRetryQueueCounter;

    private static final String DELAY_QUEUE_NAME = "alert_notify_delay_queue";
    private static final String PRODUCER = "producer";
    private static final String CONSUMER = "consumer";

    @Override
    public void push(DelayMessageReqBO delayMessageReqBO) {
        log.info("发送延迟消息{}",JSON.toJSONString(delayMessageReqBO));
        RBlockingQueue<String> blockingQueue = redisson.getBlockingQueue(DELAY_QUEUE_NAME, JsonJacksonCodec.INSTANCE);
        RDelayedQueue<String> delayedQueue = redisson.getDelayedQueue(blockingQueue);
        delayedQueue.offer(JSON.toJSONString(delayMessageReqBO), delayMessageReqBO.getDelaySeconds(), TimeUnit.SECONDS);
        AttributesBuilder attrs = Attributes.builder();
        attrs.put(AttributeKey.stringKey(AlertMetricsConstants.DELAY_QUEUE_EVENT_TYPE), String.valueOf(delayMessageReqBO.getCode()));
        attrs.put(AttributeKey.stringKey(AlertMetricsConstants.DELAY_QUEUE_HANDLE_ROLE),PRODUCER);
        alertRetryQueueCounter.add(1,attrs.build());
    }


    @Override
    public void afterPropertiesSet() throws Exception {
        AtomicReference<RBlockingQueue<String>> blockingQueue = new AtomicReference<>(redisson.getBlockingQueue(DELAY_QUEUE_NAME, JsonJacksonCodec.INSTANCE));
        Thread delayQueueHandleThread = new Thread(() -> {
            while (true) {
                try {
                    String queueMsg = blockingQueue.get().take();
                    DelayMessageReqBO delayMessageReqBO = JSON.parseObject(queueMsg, DelayMessageReqBO.class);
                    //不同的延迟逻辑用不同的event
                    if (DelayMessageTypeEnum.ALERT_UPGRADE_NOTIFY.getCode().equals(delayMessageReqBO.getCode())) {
                        NotifyUpgradeDelayEvent delayInvokeEvent = JSON.parseObject(delayMessageReqBO.getMessageBody(), NotifyUpgradeDelayEvent.class);
                        eventBus.publishEvent(delayInvokeEvent);
                    } else if (DelayMessageTypeEnum.ALERT_RETRY_NOTIFY.getCode().equals(delayMessageReqBO.getCode())) {
                        AlertRetryDelayEvent alertRetryDelayEvent = JSON.parseObject(delayMessageReqBO.getMessageBody(),AlertRetryDelayEvent.class);
                        eventBus.publishEvent(alertRetryDelayEvent);
                    } else {
                        log.error("error delayMessageReqBO's code,delayMessageReqBO is {}", delayMessageReqBO);
                    }
                    AttributesBuilder attrs = Attributes.builder();
                    attrs.put(AttributeKey.stringKey(AlertMetricsConstants.DELAY_QUEUE_EVENT_TYPE), String.valueOf(delayMessageReqBO.getCode()));
                    attrs.put(AttributeKey.stringKey(AlertMetricsConstants.DELAY_QUEUE_HANDLE_ROLE),CONSUMER);
                    alertRetryQueueCounter.add(1,attrs.build());
                } catch (Exception e) {
                    //防止死循环
                    log.error("error is ", e);
                    try {
                        TimeUnit.SECONDS.sleep(30);
                        blockingQueue.set(redisson.getBlockingQueue(DELAY_QUEUE_NAME, JsonJacksonCodec.INSTANCE));
                    } catch (Exception ex) {
                        log.error("retry get queue msg error: ", ex);
                    }
                }
            }
        });
        delayQueueHandleThread.setName("delay-queue-handle");
        delayQueueHandleThread.start();
        log.info("delay-queue-handle task start!");
    }
}
