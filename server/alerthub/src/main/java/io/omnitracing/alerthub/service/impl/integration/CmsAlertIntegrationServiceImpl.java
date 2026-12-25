package io.omnitracing.alerthub.service.impl.integration;

import io.omnitracing.alerthub.DatasourceEnum;
import io.omnitracing.alerthub.StatusEnum;
import io.omnitracing.alerthub.async.event.AlertEvent;
import io.omnitracing.alerthub.common.constants.AlertEventConstants;
import io.omnitracing.alerthub.common.enums.SeverityEnum;
import io.omnitracing.alerthub.service.AlertIntegrationService;
import io.omnitracing.alerthub.util.AlertIntegrationFactoryUtils;
import io.omnitracing.alerthub.web.controller.resp.integration.CmsAlertRsp;
import io.omnitracing.alerthub.util.JsonUtils;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.time.DateUtils;
import org.springframework.stereotype.Service;

import java.text.ParseException;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

import static io.omnitracing.alerthub.async.event.AlertEvent.DURATION_LABEL;
import static io.omnitracing.alerthub.async.event.AlertEvent.POLICY_DETAIL_URL_LABEL;

/**
 * @create 2023/12/25 17:40
 */
@Slf4j
@Service("cmsAlertIntegrationService")
public class CmsAlertIntegrationServiceImpl extends AlertIntegrationService {
    @Override
    public AlertEvent integration(String key, String body) {
        if (StringUtils.isBlank(body)) {
            return null;
        }
        // Example payload sanitized for open-source distribution
        CmsAlertRsp cmsAlertRsp = JsonUtils.toObject(body, CmsAlertRsp.class);
        long recoverTime = 0;
        try {
            recoverTime = cmsAlertRsp.getRecoverTime() == null || "0".equals(cmsAlertRsp.getRecoverTime().trim()) ? 0L : DateUtils.parseDate(cmsAlertRsp.getRecoverTime(), "yyyy-MM-dd HH:mm:ss").getTime();
        } catch (ParseException e) {
            log.info("parse time error, body={}", body, e);
        }
        // 标签
        Map<String, String> labels = new HashMap<>();
        labels.put("region", cmsAlertRsp.getAlarmObjInfo().getRegion());
        labels.put(AlertEventConstants.SERVICE_NAME, cmsAlertRsp.getAlarmObjInfo().getIndexName());
        labels.put("appId", cmsAlertRsp.getAlarmObjInfo().getAppId());
        labels.put("uin", cmsAlertRsp.getAlarmObjInfo().getUin());
        labels.put(POLICY_DETAIL_URL_LABEL, cmsAlertRsp.getAlarmPolicyInfo().getPanelUrl());
        labels.put(DURATION_LABEL, String.valueOf(cmsAlertRsp.getDurationTime()));
        CmsAlertRsp.DimensionsInfo dimensionsInfo = cmsAlertRsp.getAlarmObjInfo().getDimensionsInfo();
        if (dimensionsInfo != null) {
            labels.put("unInstanceId", dimensionsInfo.getUnInstanceId());
            labels.put("objId", dimensionsInfo.getObjId());
        }
        // 包装返回
        long startTime = cmsAlertRsp.getFirstOccurTime() == null ? new Date().getTime() : cmsAlertRsp.getFirstOccurTime().getTime();
        return AlertEvent.builder()
                .withGroupId(0L)
                .withStartTime(startTime / 1000)
                .withRecoverTime(recoverTime)
                .withTitle(cmsAlertRsp.getAlarmPolicyInfo().getPolicyName())
                .withDescription(cmsAlertRsp.getContent())
                .withStatus(cmsAlertRsp.getAlarmStatus() == 0 ? StatusEnum.OK.getCode() : StatusEnum.WARNING.getCode()) // 1为告警，0为恢复
                .withSeverity(SeverityEnum.WARNING.getCode())
                .withLabels(labels)
                .withDatasourceType(DatasourceEnum.TME_CMS.getCode())
                .withDatasourceName(DatasourceEnum.TME_CMS.getName())
                .build();
    }

    @Override
    public void afterPropertiesSet() throws Exception {
        AlertIntegrationFactoryUtils.set(DatasourceEnum.TME_CMS.getCode(), this);
    }

}
