package io.omnitracing.alerthub.service.impl.integration;

import com.fasterxml.jackson.databind.JsonNode;
import io.omnitracing.alerthub.DatasourceEnum;
import io.omnitracing.alerthub.StatusEnum;
import io.omnitracing.alerthub.async.event.AlertEvent;
import io.omnitracing.alerthub.common.enums.SeverityEnum;
import io.omnitracing.alerthub.service.AlertIntegrationService;
import io.omnitracing.alerthub.service.AlertLabelConvertService;
import io.omnitracing.alerthub.util.AlertIntegrationFactoryUtils;
import io.omnitracing.alerthub.util.JsonUtils;
import io.omnitracing.alerthub.web.controller.resp.integration.TcopMetricAlertRsp;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.math.NumberUtils;
import org.apache.commons.lang3.time.DateUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.text.ParseException;
import java.time.Instant;
import java.util.*;

/**
 * @create 2023/12/19 11:32
 */
@Service("cdbAlertIntegrationService")
@Slf4j
public class TcopAlertIntegrationServiceImpl extends AlertIntegrationService {

    @Autowired
    private AlertLabelConvertService alertLabelConvertService;

    @Override
    public AlertEvent integration(String key, String body) {
        log.info("TcopAlertIntegrationServiceImpl key={}, body={}", key, body);
        if (StringUtils.isBlank(body)) {
            return null;
        }
        TcopMetricAlertRsp object = JsonUtils.toObject(body, TcopMetricAlertRsp.class);
        long startTime = Instant.now().getEpochSecond();
        long recoverTime = startTime;
        try {
            recoverTime = object.getRecoverTime() == null || "0".equals(object.getRecoverTime().trim()) ? 0L : DateUtils.parseDate(object.getRecoverTime(), "yyyy-MM-dd HH:mm:ss").getTime() / 1000;
        } catch (ParseException e) {
            log.info("parse time error, body={}, e", body, e);
        }
        // 标签
        Map<String, String> labels = new HashMap<>();
        labels.put("datasourceType", DatasourceEnum.TENCENT_CLOUD_CMS.getCode());
        JsonNode conditions = object.getAlarmPolicyInfo().getConditions();
        labels.putAll(JsonUtils.toMap(JsonUtils.toString(conditions), String.class, String.class));
        labels.put("policyTypeCName", object.getAlarmPolicyInfo().getPolicyTypeCName());
        labels.put("policyTypeEname", object.getAlarmPolicyInfo().getPolicyTypeEname());
        labels.put("duration", object.getDurationTime() + "");
        labels.put("policyDetailURL", object.getPolicyDetailURL());
        labels.put("cate", "metric");
        alertLabelConvertService.filledLabelsByAlertBody(labels,body,this.getClass());

        String title = buildTitle(object.getAlarmPolicyInfo(),conditions);
        // 包装返回
        return AlertEvent.builder()
                .withAlertId(object.getSessionId())
                .withGroupId(NumberUtils.toLong(key, 0))
                .withStartTime(object.getFirstOccurTime() == null ? startTime : (object.getFirstOccurTime().getTime() / 1000))
                .withRecoverTime(recoverTime)
                .withTitle(title)
                .withDescription(buildDescription(object.getAlarmObjInfo().getDimensions(), object.getAlarmPolicyInfo().getConditions(),title))
                // 1为告警，0为恢复
                .withStatus(object.getAlarmStatus() == 0 ? StatusEnum.OK.getCode() : StatusEnum.WARNING.getCode())
                .withSeverity(SeverityEnum.WARNING.getCode())
                .withLabels(labels)
                .withDatasourceType(DatasourceEnum.TENCENT_CLOUD_CMS.getCode())
                .withDatasourceName(DatasourceEnum.TENCENT_CLOUD_CMS.getName())
                .withLastTime(Instant.now().getEpochSecond())
                .build();
    }

    @Override
    public void afterPropertiesSet() throws Exception {
        AlertIntegrationFactoryUtils.set(DatasourceEnum.TENCENT_CLOUD_CMS.getCode(), this);
    }

    /**
     * 构建腾讯云告警标准标题
     *
     * @param alarmPolicyInfo
     * @param conditions
     * @return
     */
    private String buildTitle(TcopMetricAlertRsp.AlarmPolicyInfo alarmPolicyInfo,JsonNode conditions) {
        String title = String.format("%s | %s | %s %s %s%s",
                alarmPolicyInfo.getPolicyName(),
                alarmPolicyInfo.getPolicyTypeCName(),
                Optional.ofNullable(conditions.get("metricShowName")).map(JsonNode::asText).orElse(StringUtils.EMPTY),
                Optional.ofNullable(conditions.get("calcType")).map(JsonNode::asText).orElse(StringUtils.EMPTY),
                Optional.ofNullable(conditions.get("calcValue")).map(JsonNode::asText).orElse(StringUtils.EMPTY),
                Optional.ofNullable(conditions.get("calcUnit")).map(JsonNode::asText).orElse(StringUtils.EMPTY));
        return title;
    }

    /**
     * 构建腾讯云告警标准描述
     *
     * @param dimensions
     * @param conditions
     * @param title
     * @return
     */
    private String buildDescription(JsonNode dimensions, JsonNode conditions, String title) {
        String objName = Optional.ofNullable(dimensions.get("objName")).map(JsonNode::asText).orElse(StringUtils.EMPTY);
        String currentValue = Optional.ofNullable(conditions.get("currentValue")).map(JsonNode::asText).orElse(StringUtils.EMPTY);
        String calcUnit = Optional.ofNullable(conditions.get("calcUnit")).map(JsonNode::asText).orElse(StringUtils.EMPTY);
        String metricShowName = Optional.ofNullable(conditions.get("metricShowName")).map(JsonNode::asText).orElse(StringUtils.EMPTY);
        return String.format("%s | %s \n当前数据: %s%s(%s)", objName, title, currentValue, calcUnit, metricShowName);
    }

}
