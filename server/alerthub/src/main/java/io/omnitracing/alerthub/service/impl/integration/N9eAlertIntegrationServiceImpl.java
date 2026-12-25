package io.omnitracing.alerthub.service.impl.integration;

import com.fasterxml.jackson.core.type.TypeReference;
import io.omnitracing.alerthub.DatasourceEnum;
import io.omnitracing.alerthub.StatusEnum;
import io.omnitracing.alerthub.async.event.AlertEvent;
import io.omnitracing.alerthub.common.enums.SeverityEnum;
import io.omnitracing.alerthub.repository.domain.UserGroupMemberPO;
import io.omnitracing.alerthub.repository.domain.UserPO;
import io.omnitracing.alerthub.service.AlertIntegrationService;
import io.omnitracing.alerthub.service.UserGroupMemberService;
import io.omnitracing.alerthub.service.UserService;
import io.omnitracing.alerthub.util.AlertIntegrationFactoryUtils;
import io.omnitracing.alerthub.util.JsonUtils;
import io.omnitracing.alerthub.web.controller.req.N9eAlertRsp;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

import static io.omnitracing.alerthub.async.event.AlertEvent.*;

/**
 * <a href="https://flashcat.cloud/docs/content/flashcat-monitor/nightingale-v6/api/webhook/">官方地址</a>
 *
 * @create 2023/12/20 17:02
 */
@Service
public class N9eAlertIntegrationServiceImpl extends AlertIntegrationService {

    private static final Logger log = LoggerFactory.getLogger(N9eAlertIntegrationServiceImpl.class);

    private static final List<String> LOG_EXCLUDE_FIELDS = Arrays.asList(
            EAGLEEYE_VERSION_LABEL,
            LOG_STREAM_LABEL,
            LOG_STREAM_ID_LABEL,
            __NAME__GROUP
    );

    @Autowired
    private UserGroupMemberService userGroupMemberService;

    @Autowired
    private UserService userService;

    private static final String METRIC_CATEGORY = "metric";
    private static final String LOG_CATEGORY = "error_log";     // 对齐 nightingale 侧定义
    private static final String PROM_QL = "prom_ql";
    private static final String GROUP_ID = "group_id";
    private static final String GROUP_NAME = "group_name";
    private static final String RULE_ID = "rule_id";
    private static final String RULE_NAME = "rule_name";
    private static final String RULE_NOTE = "rule_note";
    private static final String RULE_PROD = "rule_prod";
    private static final String CLUSTER = "cluster";
    private static final String DATASOURCE_ID = "datasource_id";
    private static final String CATE = "cate";

    @Override
    public AlertEvent integration(String key, String body) {
        if (StringUtils.isBlank(body)) {
            return null;
        }
        
        N9eAlertRsp alertData = JsonUtils.toObject(body, N9eAlertRsp.class);
        HashMap<String, String> labels = buildLabels(alertData);
        
        SeverityEnum severityEnum = SeverityEnum.getByValue(alertData.getSeverity());
        
        return AlertEvent.builder()
                .withGroupId(alertData.getGroupId())
                .withGroupName(alertData.getGroupName())
                .withStartTime(alertData.getFirstTriggerTime())
                .withLastTime(alertData.getLastSentTime())
                .withTitle(alertData.getRuleName())
                .withDescription(buildDescription(alertData, labels))
                .withStatus(determineAlertStatus(alertData))
                .withLabels(labels)
                .withDatasourceType(DatasourceEnum.N9E.getCode())
                .withDatasourceName(DatasourceEnum.N9E.getName())
                .withDatasourceId(alertData.getDatasourceId())
                .withSeverity(severityEnum == null ? SeverityEnum.INFO.getCode() : severityEnum.getCode())
                .withReceivers(getReceivers(alertData).toArray(new String[0]))
                .withDisableDispatchStrategy(!alertData.isEnableDispatchStrategy())
                .withNotifyTemplateId(alertData.getNotifyTemplateId())
                .withNotifyTransformRule(alertData.getNotifyTransformRule())
                .whitEventMetricInfoJson(extractMetricJsonInfo(alertData))
                .whitEventBeginTime(alertData.getEventBeginTime())
                .withRuleId(alertData.getRuleId())
                .build();
    }

    private String extractMetricJsonInfo(N9eAlertRsp alertData) {
        if (CollectionUtils.isNotEmpty(alertData.getEventMetricInfo())) {
            return JsonUtils.toString(alertData.getEventMetricInfo());
        }
        return "";
    }

    private HashMap<String, String> buildLabels(N9eAlertRsp alertData) {
        HashMap<String, String> labels = new HashMap<>();
        if (alertData.getTagsMap() != null) {
            alertData.getTagsMap().entrySet().stream()
                    .filter(entry -> entry.getKey() != null && entry.getValue() != null && !entry.getValue().isEmpty())
                    .forEach(entry -> labels.put(entry.getKey(), entry.getValue()));
        }
        
        putLabelIfNotBlank(labels, AlertEvent.TRIGGER_VALUE_LABEL, alertData.getTriggerValue());
        putLabelIfNotBlank(labels, PROM_QL, alertData.getPromQl());
        putLabelIfNotBlank(labels, GROUP_ID, String.valueOf(alertData.getGroupId()));
        putLabelIfNotBlank(labels, GROUP_NAME, alertData.getGroupName());
        putLabelIfNotBlank(labels, RULE_ID, String.valueOf(alertData.getRuleId()));
        putLabelIfNotBlank(labels, RULE_NAME, alertData.getRuleName());
        putLabelIfNotBlank(labels, RULE_NOTE, alertData.getRuleNote());
        putLabelIfNotBlank(labels, RULE_PROD, alertData.getRuleProd());
        putLabelIfNotBlank(labels, CLUSTER, alertData.getCluster());
        putLabelIfNotBlank(labels, DATASOURCE_ID, String.valueOf(alertData.getDatasourceId()));
        putLabelIfNotBlank(labels, CATE, alertData.getRuleProd());
        
        // 处理日志样本
        processLogSample(labels);
        
        return labels;
    }

    private void putLabelIfNotBlank(HashMap<String, String> labels, String key, String value) {
        if (key != null && value != null && !value.isEmpty()) {
            labels.put(key, value);
        }
    }
    
    /**
     * 处理日志样本，如果log_sample标签存在且非空，则解析为Map结构并添加到标签中
     */
    private void processLogSample(HashMap<String, String> labels) {
        String logSample = labels.get(LOG_SAMPLE);
        if (logSample != null && !logSample.isEmpty()) {
            try {
                Map<String, Object> logSampleMap =
                        JsonUtils.toObject(logSample,  new TypeReference<Map<String, Object>>() {});

                if (logSampleMap != null) {
                    for (Map.Entry<String, Object> entry : logSampleMap.entrySet()) {
                        String key = entry.getKey();
                        Object value = entry.getValue();
                        if (key != null && value != null && !LOG_EXCLUDE_FIELDS.contains(key)) {
                            putLabelIfNotBlank(labels, key, value.toString());
                        }
                    }
                }
            } catch (Exception e) {
                log.error("Failed to parse log_sample JSON: {}", logSample, e);
                return;
            }
            labels.remove(LOG_SAMPLE);
        }
    }

    private String buildDescription(N9eAlertRsp alertData, HashMap<String, String> labels) {
        String category = alertData.getRuleProd();
        
        if (METRIC_CATEGORY.equals(category)) {
            if (CollectionUtils.isNotEmpty(alertData.getEventMetricInfo())) {
                Optional<N9eAlertRsp.EventMetricInfo> mainMetricInfo = alertData.getEventMetricInfo()
                        .stream()
                        .filter(info -> Integer.valueOf(1).equals(info.getMainMetric()))
                        .findFirst();

                if (mainMetricInfo.isPresent()) {
                    N9eAlertRsp.EventMetricInfo info = mainMetricInfo.get();
                    return String.format("触发条件:%s, 触发值%s%s", info.getDescribe(), alertData.getTriggerValue(), info.getUnit());
                }
            }
            return String.format("触发值:%s, 规则:%s", alertData.getTriggerValue(), alertData.getPromQl());
        }
        
        if (LOG_CATEGORY.equals(category) && labels.containsKey(LOG_MSG_LABEL)) {
            return labels.get(LOG_MSG_LABEL);
        }
        
        return "";
    }

    private String determineAlertStatus(N9eAlertRsp alertData) {
        return alertData.isRecovered() ? StatusEnum.OK.getCode() : StatusEnum.WARNING.getCode();
    }

    @Override
    public void afterPropertiesSet() throws Exception {
        AlertIntegrationFactoryUtils.set(DatasourceEnum.N9E.getCode(), this);
    }

    /**
     * 获取接收人信息
     *
     * @param object
     * @return
     */
    private List<String> getReceivers(N9eAlertRsp object) {
        Set<Long> userIds = new HashSet<>();
        if (CollectionUtils.isNotEmpty(object.getNotifyUsers())) {
            userIds.addAll(object.getNotifyUsers().stream().map(Long::parseLong).collect(Collectors.toSet()));
        }
        if (CollectionUtils.isNotEmpty(object.getNotifyGroups())) {
            List<UserGroupMemberPO> userGroupMemberList = userGroupMemberService.queryInGroupId(object.getNotifyGroups().stream().map(Long::parseLong).collect(Collectors.toList()));
            if (CollectionUtils.isNotEmpty(userGroupMemberList)) {
                userIds.addAll(userGroupMemberList.stream().map(UserGroupMemberPO::getUserId).collect(Collectors.toSet()));
            }
        }
        List<String> userName = new ArrayList<>();
        if (CollectionUtils.isNotEmpty(userIds)) {
            List<UserPO> userInfoList = userService.queryByUserIds(userIds);
            if (CollectionUtils.isNotEmpty(userInfoList)) {
                userName.addAll(userInfoList.stream().map(UserPO::getUsername).collect(Collectors.toList()));
            }
        }
        return userName;
    }

}
