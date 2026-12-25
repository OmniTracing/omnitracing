package io.omnitracing.alerthub.async.listener;

import io.omnitracing.alerthub.anno.EventBusListenerAnno;
import io.omnitracing.alerthub.async.EventListener;
import io.omnitracing.alerthub.cache.CacheKey;
import io.omnitracing.alerthub.common.constants.AlertEventConstants;
import io.omnitracing.alerthub.dto.operate.AuditFlapping;
import io.omnitracing.alerthub.repository.domain.HisIncidentPO;
import io.omnitracing.alerthub.service.IncidentService;
import io.omnitracing.alerthub.util.JsonUtils;
import org.apache.commons.lang3.StringUtils;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * 抖动收敛监听器: 将收敛结果写入故障 labels (flapping_converge)
 */
@Service
public class AuditFlappingListener implements EventListener {

    private static final Logger log = LoggerFactory.getLogger(AuditFlappingListener.class);

    private final IncidentService incidentService;

    private final RedissonClient redisson;

    public AuditFlappingListener(IncidentService incidentService, RedissonClient redisson) {
        this.incidentService = incidentService;
        this.redisson = redisson;
    }

    @EventBusListenerAnno(async = true)
    public void onEvent(AuditFlapping event) {
        if (event == null || event.getAuditBaseInfo() == null) {
            return;
        }

        final String incidentId = event.getAuditBaseInfo().getRefId();
        RLock lock = redisson.getLock(CacheKey.INCIDENT_UPDATE_LOCK.format(incidentId));
        lock.lock();
        try {
            HisIncidentPO hisIncidentPO = incidentService.getByIncidentId(incidentId);
            if (hisIncidentPO == null || hisIncidentPO.getId() == null) {
                log.error("AuditFlappingListener onEvent: incidentId:{} is invalid", incidentId);
                return;
            }

            Map<String, String> labelsMap = new HashMap<>();
            if (StringUtils.isNotBlank(hisIncidentPO.getLabels())) {
                labelsMap.putAll(Objects.requireNonNull(JsonUtils.toMap(hisIncidentPO.getLabels(), String.class, String.class)));
            }
            labelsMap.put(AlertEventConstants.FLAPPING_CONVERGE, String.valueOf(event.isFlappingConverge()));

            HisIncidentPO updateHisIncidentPO = new HisIncidentPO();
            updateHisIncidentPO.setId(hisIncidentPO.getId());
            updateHisIncidentPO.setLabels(JsonUtils.toString(labelsMap));
            incidentService.updateIncident(updateHisIncidentPO);
            log.info("incidentId:{} update flapping converge label", incidentId);
        } finally {
            lock.unlock();
        }
    }
}
