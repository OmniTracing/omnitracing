package io.omnitracing.alerthub.service.impl.integration;

import io.omnitracing.alerthub.DatasourceEnum;
import io.omnitracing.alerthub.StatusEnum;
import io.omnitracing.alerthub.async.event.AlertEvent;
import io.omnitracing.alerthub.common.enums.SeverityEnum;
import io.omnitracing.alerthub.service.AlertIntegrationService;
import io.omnitracing.alerthub.util.AlertIntegrationFactoryUtils;
import io.omnitracing.alerthub.web.controller.resp.integration.GrafanaRsp;
import io.omnitracing.alerthub.util.JsonUtils;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

import static io.omnitracing.alerthub.async.event.AlertEvent.EVAL_MATCHES;

/**
 * @create 2024/11/7 15:27
 */
@Slf4j
@Service("grafanaAlertIntegrationServiceImpl")
public class GrafanaAlertIntegrationServiceImpl extends AlertIntegrationService {


    @Override
    public AlertEvent integration(String key, String body) {
        if (StringUtils.isBlank(body)) {
            return null;
        }
        GrafanaRsp info = JsonUtils.toObject(body, GrafanaRsp.class);
        if (info == null) {
            return null;
        }

        // 标签
        Map<String, String> labels = new HashMap<>();
        labels.put("dashboardId", info.getDashboardId() + "");
        labels.put("orgId", info.getOrgId() + "");
        labels.put("panelId", info.getPanelId() + "");
        labels.put("ruleId", info.getRuleId() + "");
        labels.put("ruleName", info.getRuleName());
        labels.put("ruleUrl", info.getRuleUrl());
        labels.put("title", info.getTitle());
        labels.put(EVAL_MATCHES, JsonUtils.toString(info.getEvalMatches()));
        // 告警等级
        String alertSeverity = SeverityEnum.WARNING.getCode();
        if (info.getTags() != null) {
            String severity = info.getTags().getSeverity();
            // Critical > Major > Minor >  Pending
            if (StringUtils.isNotBlank(severity)) {
                if (StringUtils.equalsIgnoreCase("Critical", info.getState())) {
                    alertSeverity = SeverityEnum.CRITICAL.getCode();
                } else if (StringUtils.equalsIgnoreCase("Pending", info.getState())) {
                    alertSeverity = SeverityEnum.INFO.getCode();
                }
            }
        }
        long now = new Date().getTime() / 1000;
        // 状态
        String alertStatus = StringUtils.equalsIgnoreCase("ok", info.getState()) ? StatusEnum.OK.getCode() : StatusEnum.WARNING.getCode();
        // 恢复时间
        long recoverTime = 0;
        if (Objects.equals(alertStatus, StatusEnum.OK.getCode())) {
            recoverTime = now;
        }
        // 包装返回
        return AlertEvent.builder()
                .withGroupId(0L)
                .withStartTime(now)
                .withRecoverTime(recoverTime)
                .withTitle(info.getTitle())
                .withDescription(info.getRuleName())
                .withStatus(alertStatus) // 1为告警，0为恢复
                .withSeverity(alertSeverity)
                .withLabels(labels)
                .withDatasourceType(DatasourceEnum.GRAFANA.getCode())
                .withDatasourceName(DatasourceEnum.GRAFANA.getName())
                .build();
    }

    @Override
    public void afterPropertiesSet() throws Exception {
        AlertIntegrationFactoryUtils.set(DatasourceEnum.GRAFANA.getCode(), this);
    }
}
