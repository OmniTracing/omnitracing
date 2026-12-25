package io.omnitracing.alerthub.async.event;

import com.google.common.collect.Maps;
import io.omnitracing.alerthub.StatusEnum;
import io.omnitracing.alerthub.cache.object.ActiveIncident;
import io.omnitracing.alerthub.common.enums.IncidentProgressEnum;
import io.omnitracing.alerthub.common.enums.RecoverEnum;
import io.omnitracing.alerthub.common.enums.SeverityEnum;
import io.omnitracing.alerthub.repository.domain.HisAlertPO;
import io.omnitracing.alerthub.util.UidGenerator;
import io.omnitracing.alerthub.util.JsonUtils;
import lombok.Data;
import org.apache.commons.codec.digest.DigestUtils;
import org.springframework.beans.BeanUtils;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static com.google.common.base.Preconditions.checkArgument;

/**
 * 告警事件对象, 部分字段初始化后不可变, 否则影响指纹计算
 *
 */
@Data
public class AlertEvent implements Event {


    public static final String FINGERPRINT_LABEL = "finger_print";
    public static final String EAGLEEYE_VERSION_LABEL = "example.com";

    /**
     * N9E告警源指纹计算 Label 变量
     */
    public static final String TRIGGER_VALUE_LABEL = "trigger_value";

    /**
     * 日志告警源指纹计算 Label 变量
     */
    public static final String SPAN_ID_LABEL = "span_id";
    public static final String TRACE_ID_LABEL = "trace_id";
    public static final String TRACE_SAMPLED_LABEL = "trace.sampled";
//    public static final String HOST_IP_LABEL = "host_ip";
    public static final String WINDOW_COUNTER_LABEL = "window_counter";

    /**
     * 腾讯云告警源指纹计算 Label 变量
     */
    public static final String OBJ_NAME_LABEL = "objName";
    public static final String CURRENT_VALUE_LABEL = "currentValue";
    public static final String HISTORY_VALUE_LABEL = "historyValue";
    public static final String DURATION_LABEL = "duration";
    public static final String PERIOD_NUM_LABEL = "periodNum";
    public static final String PERIOD_LABEL = "period";
    public static final String POLICY_DETAIL_URL_LABEL = "policyDetailURL";
    // grafana evalMatches
    public static final String EVAL_MATCHES = "evalMatches";

    /**
     * 日志SampleLog相关
     */
    public static final String LOG_SAMPLE = "log_sample";
    public static final String __NAME__GROUP = "__name__";
    public static final String LOG_TIME_LABEL = "_time";
    public static final String LOG_MSG_LABEL = "_msg";
    public static final String LOG_STREAM_ID_LABEL = "_stream_id";
    public static final String LOG_STREAM_LABEL = "_stream";

    // processing_time, host_ip, thread_id, window_counter
    private final String[] fingerprintExcludeKeys = new String[]{
            // Log Sample Labels
            EAGLEEYE_VERSION_LABEL,
            LOG_TIME_LABEL,
            LOG_MSG_LABEL,
            LOG_STREAM_LABEL,
            LOG_STREAM_ID_LABEL,
            LOG_SAMPLE,
            __NAME__GROUP,

            TRIGGER_VALUE_LABEL,
            SPAN_ID_LABEL,
            TRACE_ID_LABEL,
            TRACE_SAMPLED_LABEL,
            WINDOW_COUNTER_LABEL,

            OBJ_NAME_LABEL,
            CURRENT_VALUE_LABEL,
            HISTORY_VALUE_LABEL,
            DURATION_LABEL,
            PERIOD_NUM_LABEL,
            PERIOD_LABEL,
            POLICY_DETAIL_URL_LABEL,
            EVAL_MATCHES,
    };

    /**
     * 事件ID
     */
    private Long id;

    // 告警 ID
    private String alertId;

    // 告警标题
    private String title;

    // 告警描述
    private String description;

    // 严重程度
    private String severity;

    /**
     * 告警状态
     *
     * @see StatusEnum
     */
    private String status;

    // 关联凭证 (上游或自身告警规则的rule_id, 或上游alert_id)
    private String alertRefKey;

    // 业务分组 id
    private long groupId = 0;

    // 业务分组名
    private String groupName;

    // 处理进度 (triggered / closed)
    private String progress;

    // 告警源 id (n9e 产生的告警为 0)
    private Long datasourceId;

    // 告警源类型 @see DatasourceEnum
    private String datasourceType;

    // 告警源 名称 (n9e 产生的告警为 n9e)
    private String datasourceName;

    // 首次触发时间 (接收到首个事件的事件), 秒时间戳
    private long startTime;
    // 恢复时间, 秒时间戳
    private long recoverTime;
    // 最新事件时间 (接收到的最新事件时间), 秒时间戳
    private long lastTime;
    // 关闭时间, 不同于 endtime,
    private long closeTime;

    // 关联事件数
    private long eventCnt;

    // 告警接收人, ioa英文名
    private String[] receivers;

    // 是否允许使用分派策略
    private boolean disableDispatchStrategy;

    // 告警通知模版id
    private long notifyTemplateId;

    // 告警通知模版转换脚本
    private String notifyTransformRule;

    // 告警标签
    private final Map<String, String> labels = Maps.newHashMap();

    // 相关指标信息json
    private String eventMetricInfoJson;

    // 告警事件开始的事件
    private Long eventBeginTime;

    // 对象初始化阶段就已经确定
    private String hash;

    /**
     * 规则ID
     */
    private long ruleId;

    public String fingerprint() {
        if (!labels.isEmpty() && labels.containsKey("finger_print")) {
            // 早期走运维错误日志的告警事件中已经在上层 flink 聚合计算侧生成了指纹, 直接返回
            return labels.get("finger_print");
        }

        StringBuilder label_factor = new StringBuilder();
        List<String> orderedKeys = labels.keySet().stream()
                .filter(k -> Arrays.stream(fingerprintExcludeKeys).noneMatch(k::equals))
                .sorted().collect(Collectors.toList());
        orderedKeys.forEach(k -> {
            String v = labels.getOrDefault(k, "");
            label_factor.append(k).append("=").append(v).append(",");
        });
        label_factor.append("group=").append(this.groupId).append(",");
        label_factor.append("title=").append(this.title).append(",");
        label_factor.append("severity=").append(this.severity);

        return DigestUtils.sha256Hex(label_factor.toString());
    }

    public long getLastTime() {
        if (lastTime <= 0) {
            this.lastTime = Instant.now().getEpochSecond();
        }
        return lastTime;
    }

    public long getStartTime() {
        if (startTime <= 0) {
            this.startTime = Instant.now().getEpochSecond();
        }
        return startTime;
    }

    /**
     * 生成新故障
     */
    public ActiveIncident generateIncident(String mode) {
        return new ActiveIncident(this, mode);
    }

    public static AlertEventBuilder builder() {
        return new AlertEventBuilder();
    }

    public static final class AlertEventBuilder {

        private final AlertEvent production = new AlertEvent();

        private AlertEventBuilder() {
        }

        public AlertEventBuilder withAlertId(String alertId) {
            this.production.alertId = alertId;
            return this;
        }

        public AlertEventBuilder withTitle(String title) {
            this.production.title = title;
            return this;
        }

        public AlertEventBuilder withDescription(String description) {
            this.production.description = description;
            return this;
        }

        public AlertEventBuilder withSeverity(String alertSeverity) {
            this.production.severity = alertSeverity;
            return this;
        }

        public AlertEventBuilder withStatus(String alertStatus) {
            this.production.status = alertStatus;
            return this;
        }

        public AlertEventBuilder withAlertRefKey(String alertRefKey) {
            this.production.alertRefKey = alertRefKey;
            return this;
        }

        public AlertEventBuilder withGroupId(long groupId) {
            this.production.groupId = groupId;
            return this;
        }

        public AlertEventBuilder withGroupName(String groupName) {
            this.production.groupName = groupName;
            return this;
        }

        public AlertEventBuilder withProgress(String progress) {
            this.production.progress = progress;
            return this;
        }

        public AlertEventBuilder withDatasourceId(Long datasourceId) {
            this.production.datasourceId = datasourceId;
            return this;
        }

        public AlertEventBuilder withDatasourceType(String datasourceType) {
            this.production.datasourceType = datasourceType;
            return this;
        }

        public AlertEventBuilder withDatasourceName(String datasourceName) {
            this.production.datasourceName = datasourceName;
            return this;
        }

        public AlertEventBuilder withStartTime(Long startTime) {
            // 给个默认值，不然前端展示会出现时间为负数
            if (startTime == null || startTime == 0L) {
                startTime = Instant.now().getEpochSecond();
            }
            // 毫秒 转 秒
            if (String.valueOf(startTime).length() == 13) {
                startTime = (startTime / 1000);
            }
            this.production.startTime = startTime;
            return this;
        }

        public AlertEventBuilder withRecoverTime(Long recoverTime) {
            this.production.recoverTime = recoverTime;
            return this;
        }

        public AlertEventBuilder withLastTime(Long lastTime) {
            this.production.lastTime = lastTime;
            return this;
        }

        public AlertEventBuilder withCloseTime(Long closeTime) {
            this.production.closeTime = closeTime;
            return this;
        }

        public AlertEventBuilder withEventCnt(Long eventCnt) {
            this.production.eventCnt = eventCnt;
            return this;
        }

        public AlertEventBuilder withReceivers(String[] receivers) {
            this.production.receivers = receivers;
            return this;
        }

        public AlertEventBuilder withLabels(Map<String, String> labels) {
            if (labels != null) {
                this.production.labels.putAll(labels);
            }
            return this;
        }

        public AlertEventBuilder withLabel(String key, String value) {
            checkArgument(key != null, "label key should not be null");
            this.production.labels.put(key, value);
            return this;
        }

        public AlertEventBuilder withDisableDispatchStrategy(boolean disableDispatchStrategy) {
            this.production.disableDispatchStrategy = disableDispatchStrategy;
            return this;
        }

        public AlertEventBuilder withNotifyTemplateId(long notifyTemplateId) {
            this.production.notifyTemplateId = notifyTemplateId;
            return this;
        }

        public AlertEventBuilder withNotifyTransformRule(String notifyTransformRule) {
            this.production.notifyTransformRule = notifyTransformRule;
            return this;
        }

        public AlertEventBuilder whitEventMetricInfoJson(String eventMetricInfoJson) {
            this.production.eventMetricInfoJson = eventMetricInfoJson;
            return this;
        }

        public AlertEvent build() {
            this.production.hash = production.fingerprint();
            if (!this.production.labels.containsKey(FINGERPRINT_LABEL)) {
                withLabel(FINGERPRINT_LABEL, production.hash);
            }
            return production;
        }
        public AlertEventBuilder whitEventBeginTime(Long eventBeginTime){
            this.production.eventBeginTime = eventBeginTime;
            return this;
        }

        public AlertEventBuilder withRuleId(long ruleId) {
            this.production.ruleId = ruleId;
            return this;
        }
    }

    /**
     * event转成alert po
     * @return
     */
    public HisAlertPO toHisAlertPo(){
        HisAlertPO hisAlertPO = new HisAlertPO();
        SeverityEnum severityEnum = SeverityEnum.getByCode(this.getSeverity());
        StatusEnum statusEnum = StatusEnum.getByCode(this.getStatus());
        BeanUtils.copyProperties(this, hisAlertPO);
        hisAlertPO.setSeverity(severityEnum == null ? SeverityEnum.WARNING.getVal() : severityEnum.getVal());
        hisAlertPO.setStatus(statusEnum == null ? StatusEnum.WARNING.getVal() : statusEnum.getVal());
        hisAlertPO.setAlertId(UidGenerator.genUUID());
        hisAlertPO.setLabels(JsonUtils.toString(this.getLabels()));
        long now = Instant.now().getEpochSecond();
        hisAlertPO.setStartTime(now);
        hisAlertPO.setLastTime(now);
        boolean isRecover = StatusEnum.OK == StatusEnum.getByValue(hisAlertPO.getStatus());
        if (isRecover) {
            hisAlertPO.setStatus(StatusEnum.OK.getVal());
            hisAlertPO.setProgress(IncidentProgressEnum.CLOSED.getCode());
            hisAlertPO.setRecoverTime(now);
            hisAlertPO.setCloseTime(now);
            hisAlertPO.setIsRecovered(RecoverEnum.RECOVERED.getVal());
        } else {
            hisAlertPO.setLastTime(now);
            hisAlertPO.setIsRecovered(RecoverEnum.TRIGGERING.getVal());
            hisAlertPO.setProgress(IncidentProgressEnum.TRIGGERED.getCode());
        }
        hisAlertPO.setEventMetricInfoJson(this.getEventMetricInfoJson());
        hisAlertPO.setEventBeginTime(this.getEventBeginTime());
        return hisAlertPO;
    }
}
