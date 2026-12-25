package io.omnitracing.alerthub.async.listener;

import io.omnitracing.alerthub.anno.EventBusListenerAnno;
import io.omnitracing.alerthub.async.EventListener;
import io.omnitracing.alerthub.async.event.OperateAuditEvent;
import io.omnitracing.alerthub.dto.operate.AuditBaseInfo;
import io.omnitracing.alerthub.repository.domain.HubOperateAuditPO;
import io.omnitracing.alerthub.service.OperateAuditService;
import io.omnitracing.alerthub.util.UserUtil;
import io.omnitracing.alerthub.util.JsonUtils;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Service;

import java.util.Date;

/**
 * 监听审计日志
 * @create 2023/12/21 20:36
 */
@Service
@Order
@Slf4j
public class OperateAuditEventListenerImpl implements EventListener {

    @Autowired
    private OperateAuditService operateAuditService;

    @EventBusListenerAnno(async = true)
    public void onEvent(OperateAuditEvent operateAuditEvent) {
        log.info("operateAuditEvent={}", JsonUtils.toString(operateAuditEvent));
        if (operateAuditEvent == null || operateAuditEvent.getAuditBaseInfo() == null || operateAuditEvent.getAuditBaseInfo().getType() == null) {
            log.info("OperateAuditEventListenerImpl error,operateAuditEvent={}", operateAuditEvent);
            return;
        }
        AuditBaseInfo auditBaseInfo = operateAuditEvent.getAuditBaseInfo();
        HubOperateAuditPO entity = new HubOperateAuditPO();
        BeanUtils.copyProperties(auditBaseInfo, entity);
        Date createAt = new Date();
        entity.setCreateAt(createAt)
                .setUpdateAt(createAt)
                .setUpdateBy(entity.getCreatorId())
                .setType(auditBaseInfo.getType().getCode())
                .setDetail(JsonUtils.toString(operateAuditEvent))
        ;
        if (StringUtils.isBlank(entity.getCreatorId())) {
            entity.setCreatorId(UserUtil.SYSTEM);
        }
        if (StringUtils.isBlank(entity.getAccountId())) {
            entity.setAccountId(UserUtil.SYSTEM);
        }
        if (StringUtils.isBlank(entity.getUpdateBy())) {
            entity.setUpdateBy(UserUtil.SYSTEM);
        }
        operateAuditService.insert(entity);
    }
}
