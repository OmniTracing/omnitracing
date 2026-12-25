package io.omnitracing.alerthub.async.listener;

import io.omnitracing.alerthub.OperateAuditTypeEnum;
import io.omnitracing.alerthub.anno.EventBusListenerAnno;
import io.omnitracing.alerthub.async.EventListener;
import io.omnitracing.alerthub.cache.CacheKey;
import io.omnitracing.alerthub.cache.CacheManager;
import io.omnitracing.alerthub.common.constants.AlertEventConstants;
import io.omnitracing.alerthub.dto.operate.AuditBaseInfo;
import io.omnitracing.alerthub.dto.operate.AuditSilence;
import io.omnitracing.alerthub.repository.domain.HisIncidentPO;
import io.omnitracing.alerthub.service.IncidentService;
import io.omnitracing.alerthub.util.JsonUtils;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * @date 2026/9/20
 * @description 静默故障监听器
 */
@Service
@Slf4j
public class AuditSilenceListener implements EventListener {

    @Autowired
    private IncidentService incidentService;

    @Autowired
    private RedissonClient redisson;

    @EventBusListenerAnno(async = true)
    public void onEvent(AuditSilence event) {
        if (event == null || event.getAuditBaseInfo() == null) {
            return;
        }

        AuditBaseInfo auditBaseInfo = event.getAuditBaseInfo();
        String incidentId = auditBaseInfo.getRefId();
        if (!OperateAuditTypeEnum.I_M_SILENCE.equals(auditBaseInfo.getType())) {
            return;
        }

        RLock lock = redisson.getLock(CacheKey.INCIDENT_UPDATE_LOCK.format(incidentId));
        lock.lock();
        try {
            HisIncidentPO hisIncidentPO = incidentService.getByIncidentId(incidentId);
            if (hisIncidentPO == null || hisIncidentPO.getId() == null) {
                log.error("AuditSilenceListener onEvent: incidentId:{} is invalid", incidentId);
                return;
            }

            //静默标签更新
            String labels = hisIncidentPO.getLabels();
            Map<String,Object> labelsMap = JsonUtils.toMap(labels, String.class,Object.class);
            labelsMap.put(AlertEventConstants.SILENCE_RULE_ID, event.getSilenceRuleId());
            HisIncidentPO updateHisIncidentPO = new HisIncidentPO();
            updateHisIncidentPO.setId(hisIncidentPO.getId());
            updateHisIncidentPO.setLabels(JsonUtils.toString(labelsMap));
            incidentService.updateIncident(updateHisIncidentPO);
            log.info("incidentId:{} update silence label", incidentId);
        } finally {
            lock.unlock();
        }
    }
}
