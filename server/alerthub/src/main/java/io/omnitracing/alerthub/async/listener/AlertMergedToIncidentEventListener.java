package io.omnitracing.alerthub.async.listener;

import io.omnitracing.alerthub.anno.EventBusListenerAnno;
import io.omnitracing.alerthub.async.EventBus;
import io.omnitracing.alerthub.async.EventListener;
import io.omnitracing.alerthub.async.event.AlertEvent;
import io.omnitracing.alerthub.async.event.AlertMergeToIncidentEvent;
import io.omnitracing.alerthub.async.event.AlertRecoverEvent;
import io.omnitracing.alerthub.cache.CacheKey;
import io.omnitracing.alerthub.cache.CacheManager;
import io.omnitracing.alerthub.cache.object.ActiveIncident;
import io.omnitracing.alerthub.dto.operate.AuditSystemNew;
import io.omnitracing.alerthub.exception.BizException;
import io.omnitracing.alerthub.service.IncidentService;
import io.omnitracing.alerthub.service.impl.AlertService;
import org.redisson.api.RDelayedQueue;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

import static com.google.common.base.Preconditions.checkArgument;
import static com.google.common.base.Preconditions.checkNotNull;
import static io.omnitracing.alerthub.cache.CacheKey.INCIDENT_AUTO_CLOSE_DELAYED_QUEUE;
import static org.apache.commons.lang3.StringUtils.isNotBlank;

@Service
public class AlertMergedToIncidentEventListener implements EventListener {

    private static final Logger log = LoggerFactory.getLogger(AlertMergedToIncidentEventListener.class);

    private final AlertService alertService;

    private final IncidentService incidentService;

    private final EventBus eventBus;

    private final CacheManager cacheManager;

    private final RedissonClient redisson;

    private final RDelayedQueue<String>     inflightIncObjectQueue;


    public AlertMergedToIncidentEventListener(AlertService alertService,
                                              IncidentService incidentService,
                                              EventBus eventBus,
                                              CacheManager cacheManager,
                                              RedissonClient redisson) {
        this.alertService = alertService;
        this.incidentService = incidentService;
        this.eventBus = eventBus;
        this.cacheManager = cacheManager;
        this.redisson = redisson;

        this.inflightIncObjectQueue = cacheManager.getRDelayedQ(INCIDENT_AUTO_CLOSE_DELAYED_QUEUE.format());
    }

    /**
     * 告警: 告警合并至故障事件Handler
     */
    @EventBusListenerAnno(async = false)
    public void handleAlertMergeToIncidentEvent(AlertMergeToIncidentEvent event) {
        this.doValidate(event);

        final AlertEvent alert = event.getMergedEvent();
        final ActiveIncident incident = event.getTargetIncident();

        long gid = alert.getGroupId();
        String aid = alert.getAlertId();
        String iid = incident.getIncidentId();

        boolean existsRef = alertService.existsIncidentRef(gid, aid, iid);
        // 1. 检查是否已存在告警与故障的关联, true 返回
        if (existsRef) {
            // 更新故障 lastAlertTimes, 这里只是辅助聚合滑动窗口计算， 不持久化, So~ DB跟缓存会有不一致
            incidentService.updateLastAlertTime(alert, incident);
            return;
        }

        RLock lock = redisson.getLock(CacheKey.INCIDENT_UPDATE_LOCK.format(iid));
        lock.lock();

        boolean existsIncident = false;
        try {
            // 2. 检查故障是否已存在, 如不存在落表 & 级联产生'故障: 触发' 事件
            existsIncident = incidentService.existsIncident(gid, iid);
            if (!existsIncident) {
                // sync insert
                incidentService.saveIncident(incident);
            }
            // 3. 更新告警关联故障 id && 更新故障关联告警列表缓存
            incidentService.mergeAlertToIncident(alert, incident);

        } catch (BizException e) {
            log.error("merge alert to incident failed", e);
        } finally {
            lock.unlock();
        }

        if (!existsIncident) {
            startAutoCloseTimer(incident);
            try {
                eventBus.publishEvent(AuditSystemNew.toAuditNew(incident));
            } catch (Exception e) {
                log.error("incident log audit operate error", e);
            }
        }

    }

    // 发送延迟消息, 24h后无人处理自动关闭
    private void startAutoCloseTimer(ActiveIncident incident) {
        inflightIncObjectQueue.offer(incident.getIncidentId(), 24, TimeUnit.HOURS);
    }

    /**
     * 监听告警恢复事件, 完成故障自动恢复
     */
    @EventBusListenerAnno
    public void handleAlertRecoverEvent(AlertRecoverEvent event) {
        AlertEvent recoverEvent = event.getEvent();
        if (recoverEvent == null) {
            log.error("Handle alertRecoverEvent failed, event property should not be null");
            return;
        }
        try {
            incidentService.tryRecover(recoverEvent);
        } catch (BizException e) {
            log.error("try recover incident failed", e);
        }
    }

    private void doValidate(AlertMergeToIncidentEvent event) {
        checkNotNull(event.getMergedEvent(), "merged event should not be null");
        checkNotNull(event.getTargetIncident(), "target incident should not be null");

        long gid = event.getMergedEvent().getGroupId();
        checkArgument(gid > 0, "groupId is invalid: " + gid);

        checkArgument(isNotBlank(event.getMergedEvent().getAlertId()), "alertId is invalid: " + event.getMergedEvent().getAlertId());
        checkArgument(isNotBlank(event.getTargetIncident().getIncidentId()), "incidentId is invalid: " + event.getTargetIncident().getIncidentId());
    }

}
