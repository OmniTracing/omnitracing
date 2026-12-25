package io.omnitracing.alerthub.service.impl.integration;

import io.omnitracing.alerthub.DatasourceEnum;
import io.omnitracing.alerthub.StatusEnum;
import io.omnitracing.alerthub.async.event.AlertEvent;
import io.omnitracing.alerthub.common.enums.SeverityEnum;
import io.omnitracing.alerthub.service.AlertIntegrationService;
import io.omnitracing.alerthub.util.AlertIntegrationFactoryUtils;
import io.omnitracing.alerthub.web.controller.resp.integration.CustomAlertRsp;
import io.omnitracing.alerthub.util.JsonUtils;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * @create 2024/4/22 19:41
 */
@Slf4j
@Service("customInterationService")
public class CustomInterationServiceImpl extends AlertIntegrationService {
    @Override
    public AlertEvent integration(String key, String body) {
        if (StringUtils.isBlank(body)) {
            return null;
        }
        CustomAlertRsp customAlertRsp = JsonUtils.toObject(body, CustomAlertRsp.class);
        // 包装返回
        StatusEnum statusEnum = StatusEnum.getByCode(customAlertRsp.getStatus());
        SeverityEnum severityEnum = SeverityEnum.getByCode(customAlertRsp.getSeverity());
        Map<String, String> labels = new HashMap<>();
        labels.put("cate", "metric");
        if (customAlertRsp.getLabels() != null) {
            for (Map.Entry<String, Object> entry : customAlertRsp.getLabels().entrySet()) {
                labels.put(entry.getKey(), String.valueOf(entry.getValue()));
            }
        }
        List<String> receivers = customAlertRsp.getReceivers();
        String[] array = null;
        if (CollectionUtils.isNotEmpty(receivers)) {
            array = receivers.toArray(new String[0]);
        }
        return AlertEvent.builder()
                .withGroupId(0L)
                .withStartTime(customAlertRsp.getStartTime() == null ? 0L : customAlertRsp.getStartTime())
                .withRecoverTime(customAlertRsp.getRecoverTime() == null ? 0L : customAlertRsp.getRecoverTime())
                .withTitle(customAlertRsp.getTitle())
                .withDescription(customAlertRsp.getDescription())
                .withStatus(statusEnum == null ? StatusEnum.WARNING.getCode() : statusEnum.getCode()) // 1为告警，0为恢复
                .withSeverity(severityEnum == null ? SeverityEnum.WARNING.getCode() : severityEnum.getCode())
                .withLabels(labels)
                .withDatasourceType(DatasourceEnum.CUSTOM.getCode())
                .withDatasourceName(DatasourceEnum.CUSTOM.getName())
                .withReceivers(array)
                .build();
    }

    @Override
    public void afterPropertiesSet() throws Exception {
        AlertIntegrationFactoryUtils.set(DatasourceEnum.CUSTOM.getCode(), this);
    }
}
