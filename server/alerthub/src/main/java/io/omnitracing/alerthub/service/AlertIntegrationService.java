package io.omnitracing.alerthub.service;

import io.omnitracing.alerthub.StatusEnum;
import io.omnitracing.alerthub.async.EventBus;
import io.omnitracing.alerthub.async.event.AlertEvent;
import io.omnitracing.alerthub.async.event.AlertRecoverEvent;
import io.omnitracing.alerthub.common.constants.AlertEventConstants;
import io.omnitracing.alerthub.common.enums.IncidentProgressEnum;
import io.omnitracing.alerthub.common.enums.SeverityEnum;
import io.omnitracing.alerthub.handler.Execution;
import io.omnitracing.alerthub.repository.domain.AlertEventPO;
import io.omnitracing.alerthub.repository.domain.BizGroupPO;
import io.omnitracing.alerthub.repository.domain.GroupIntegrationPO;
import io.omnitracing.alerthub.repository.domain.HisAlertPO;
import io.omnitracing.alerthub.repository.mapper.BizGroupMapper;
import io.omnitracing.alerthub.service.impl.AlertIntegrationConfigService;
import io.omnitracing.alerthub.service.impl.AlertService;
import io.omnitracing.alerthub.util.UserUtil;
import io.omnitracing.alerthub.util.JsonUtils;
import io.opentelemetry.api.common.AttributeKey;
import io.opentelemetry.api.common.Attributes;
import io.opentelemetry.api.common.AttributesBuilder;
import io.opentelemetry.api.metrics.LongCounter;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Map;


/**
 * @create 2023/12/15 16:19
 */
@Service
@Slf4j
public abstract class AlertIntegrationService implements InitializingBean {

    protected static final String MISS_MATCH_GROUP_NAME = "Unknown";

    @Autowired
    private Execution execution;

    @Autowired
    private AlertService alertService;

    @Autowired
    private AlertEventService alertEventService;

    @Autowired
    private AlertHubAsyncEsSyncService alertHubAsyncEsSyncService;

    @Autowired
    private EventBus eventBus;

    @Autowired
    private AlertIntegrationConfigService alertIntegrationConfigService;

    @Autowired
    private BizGroupMapper bizGroupMapper;

    /**
     * 默认组ID
     */
    @Value("${alert.integration.defaultGroupId:5}")
    private long defaultGroupId;

    @Autowired
    @Qualifier("alertServiceCounter")
    private LongCounter counter;

    /**
     * 服务名
     */
    private final static String SERVICE_NAME = "service";

    /**
     * 类型，错误日志、夜莺等
     */
    private final static String TYPE = "type";

    /**
     * 组ID
     */
    private final static String GROUP_NAME = "group_name";

    /**
     * 处理告警事件
     *
     * @param key
     * @param body
     */
//    @Async("asyncTaskExecutor")
    public void handleEvent(String key, String body) {
        try {
            // 根据不同的告警源映射出告警事件，具体实现为子类
            AlertEvent alertEvent = this.integration(key, body);
            // 获取groupId
            String groupName = MISS_MATCH_GROUP_NAME;
            long groupId = alertEvent.getGroupId();
            if (groupId <= 0) {
                // 通过key查询分组信息
                GroupIntegrationPO groupIntegration = alertIntegrationConfigService.getByKey(key);
                // 夜莺待处理
                if (groupIntegration == null) {
                    // TODO 异常
                    log.info("handleEvent could not find group, key={}", key);
                    alertEvent.setGroupId(defaultGroupId);
                } else {
                    // 获取groupId
                    groupId = groupIntegration.getGroupId();
                    alertEvent.setGroupId(groupId);
                }
            }
            if (alertEvent.getGroupId() < 0) {
                log.info("handleEvent could not find group, key={}", key);
                return;
            }
            try {
                BizGroupPO bizGroupPO = bizGroupMapper.selectById(alertEvent.getGroupId());
                if (bizGroupPO != null) {
                    groupName = bizGroupPO.getName();
                }
            } catch (Exception e) {
                log.info("Enrich group name to alertEvent error", e);
            }
            alertEvent.setGroupName(groupName);
            long startTime = Instant.now().getEpochSecond();
            if (alertEvent.getStartTime() <= 0L) {
                alertEvent.setStartTime(startTime);
            }
            if (alertEvent.getLastTime() <= 0L) {
                alertEvent.setLastTime(startTime);
            }
            // 是否是恢复事件
            boolean isRecover = StatusEnum.OK == StatusEnum.getByCode(alertEvent.getStatus());
            alertEvent.setProgress(isRecover ? IncidentProgressEnum.CLOSED.getCode() : IncidentProgressEnum.TRIGGERED.getCode());
            // 先插入alert表
            HisAlertPO hisAlertPO = this.saveOrUpdateAlert(alertEvent);
            AlertEventPO alertEventPO = buildAlertEventPO(alertEvent, hisAlertPO.getAlertId());
            alertEventService.save(alertEventPO);
            alertHubAsyncEsSyncService.syncAlertEventAsync(alertEventPO);
            alertEvent.setId(alertEventPO.getId());
            alertEvent.setAlertId(hisAlertPO.getAlertId());
            // 告警恢复处理
            if (isRecover) {
                // 恢复告警事件状态, 通知AlertRecoverEvent
                eventBus.publishEvent(AlertRecoverEvent.toRecoverEvent(alertEvent));
            } else {
                try {
                    execution.executeRootHandler(alertEvent);
                } catch (Exception e) {
                    log.error("executeRootHandler error,alertEvent=" + alertEvent, e);
                }
            }
            // 上报数据
            try {
                record(alertEvent);
            } catch (Exception e) {
                log.info("report event error", e);
            }

        } catch (Exception e) {
            log.info("handleEvent error", e);
        }
    }

    /**
     * 告警源集成，有具体的子类实现
     *
     * @param key
     * @param body
     * @return
     */
    public abstract AlertEvent integration(String key, String body);

    /**
     * 插入alert表
     *
     * @param alertEvent
     */
    private HisAlertPO saveOrUpdateAlert(AlertEvent alertEvent) {
        // 查看是否有记录
        String hash = alertEvent.getHash();
        List<HisAlertPO> hisAlertList = alertService.findAlertByHash(alertEvent.getGroupId(), hash);
        // 转成po
        HisAlertPO insert = alertEvent.toHisAlertPo();
        // 不存在的话，则插入, 或者alert已经恢复了,但是event是未恢复的
        if (CollectionUtils.isEmpty(hisAlertList) || (hisAlertList.get(0).getStatus() == StatusEnum.OK.getVal() && insert.getStatus() != StatusEnum.OK.getVal())) {
            alertService.insert(insert);
            return insert;
        }
        HisAlertPO existHisAlert = hisAlertList.get(0);
        // 转成po
        HisAlertPO update = new HisAlertPO()
                .setStatus(insert.getStatus())
                .setRecoverTime(insert.getRecoverTime())
                .setIsRecovered(insert.getIsRecovered())
                .setLastTime(insert.getLastTime());
        update.setId(existHisAlert.getId());
        // 处理恢复事件
        boolean isRecover = StatusEnum.OK == StatusEnum.getByValue(update.getStatus());
        // 移除Redis
        if (isRecover) {
            update.setProgress(IncidentProgressEnum.CLOSED.getCode());
        }
        if (alertEvent.getEventCnt() > 0) {
            update.setEventCnt(existHisAlert.getEventCnt() + alertEvent.getEventCnt());
        } else {
            update.setEventCnt(existHisAlert.getEventCnt() + 1);
        }
        alertService.updateById(update);
        return existHisAlert;
    }

    /**
     * 上报数据
     *
     * @param alertEvent
     */
    private void record(AlertEvent alertEvent) {
        String serviceName = extractServiceName(alertEvent.getLabels());
        if (StringUtils.isBlank(serviceName)) {
            log.info("report serviceName or indexName is null; alertEvent={} ", JsonUtils.toString(alertEvent));
            return;
        }
        AttributesBuilder errorAttr = Attributes.builder();
        errorAttr.put(AttributeKey.stringKey(SERVICE_NAME), serviceName);
        errorAttr.put(AttributeKey.stringKey(TYPE), alertEvent.getDatasourceType());
        errorAttr.put(String.valueOf(AttributeKey.stringKey(GROUP_NAME)), alertEvent.getGroupName());
        this.counter.add(1, errorAttr.build());
        log.info("report alertEvent={}", JsonUtils.toString(alertEvent));
    }

    private String extractServiceName(Map<String, String> labels) {
        if (labels == null) {
            return null;
        }
        String serviceName = labels.get(AlertEventConstants.SERVICE_NAME);
        if (StringUtils.isBlank(serviceName)) {
            serviceName = labels.get(AlertEventConstants.INDEX_NAME);
        }
        if (StringUtils.isBlank(serviceName)) {
            return null;
        }
        int parenIdx = serviceName.indexOf('(');
        String normalized = parenIdx >= 0 ? serviceName.substring(0, parenIdx) : serviceName;
        return normalized.trim();
    }

    private AlertEventPO buildAlertEventPO(AlertEvent alertEvent, String alertId) {
        AlertEventPO po = new AlertEventPO();
        BeanUtils.copyProperties(alertEvent, po);
        Date now = new Date();
        po.setCreateAt(now);
        po.setUpdateAt(now);
        po.setCreateBy(UserUtil.SYSTEM);
        po.setUpdateBy(UserUtil.SYSTEM);
        po.setLabels(JsonUtils.toString(alertEvent.getLabels()));
        SeverityEnum severityEnum = SeverityEnum.getByCode(alertEvent.getSeverity());
        StatusEnum statusEnum = StatusEnum.getByCode(alertEvent.getStatus());
        po.setSeverity(severityEnum == null ? SeverityEnum.WARNING.getVal() : severityEnum.getVal());
        po.setStatus(statusEnum == null ? StatusEnum.WARNING.getVal() : statusEnum.getVal());
        po.setAlertId(alertId);
        return po;
    }

}
