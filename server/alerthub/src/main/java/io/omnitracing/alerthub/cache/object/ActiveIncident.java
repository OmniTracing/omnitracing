package io.omnitracing.alerthub.cache.object;

import io.omnitracing.alerthub.async.event.AlertEvent;
import io.omnitracing.alerthub.util.UidGenerator;
import io.omnitracing.alerthub.util.ValueExtractor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static io.omnitracing.alerthub.cache.object.MatchCondition.IN_OPER;
import static io.omnitracing.alerthub.cache.object.MatchCondition.NOTIN_OPER;
import static io.micrometer.core.instrument.util.StringUtils.isBlank;
import static io.micrometer.core.instrument.util.StringUtils.isNotBlank;
import static java.util.stream.Collectors.toList;

/**
 * incident_id 				string  是   故障 ID
 * title  						string  是   故障标题
 * description 				string  否   故障描述
 * impact  					string  否   故障影响
 * root_cause  				string  否   故障根本原因
 * resolution  				string  否   故障解决办法
 * severity   		        string  是   严重程度，枚举值：Critical，Warning，Info
 * status 			        string  是   故障状态，枚举值：Critical，Warning，Info，Ok
 * progress    				string  是   处理进度，枚举值：Triggered，Processing，Closed
 * created_at  				int64   是   创建时间
 * updated_at  				int64   是   更新时间
 * start_time  				int64   是   触发时间，Unix 秒时间戳
 * last_time   				int64   否   最新事件时间，关联告警中的最新事件推送时间，Unix 秒时间戳，默认为 0
 * end_time    				int64   否   恢复时间，关联的告警全部恢复时，故障也会自动恢复，Unix 秒时间戳，默认为 0
 * ack_time    				int64   否   首次认领时间，故障可被多人认领，此时间为最早的认领时间。Unix 秒时间戳，默认为 0
 * close_time  				int64   否   关闭时间，end_time代表故障恢复时间，close_time代表处理进度的关闭时间，故障恢复时会同时关闭，故障关闭时不影响故障恢复。Unix 秒时间戳，默认为 0
 * snoozed_before  			int64   否   屏蔽截止时间
 * labels  		map[string]string   否   标签 KV，Key 和 Value 均为字符串。手动创建时无此信息，自动创建时为聚合的第一条告警的标签信息
 * creator 					Person  否   创建人员信息，仅手动创建故障时存在
 * closer  					Person  否   关闭人员信息，仅手动关闭故障时存在
 * responders  			[]Responder 否   处理人员信息列表
 * alert_cnt   				int64   否   关联告警个数
 * group_id  					int64   否   业务组ID，为0代表不属于任何组
 * group_name    				string  否   业务组名称
 * detail_url  				string  是   详情地址
 * agg_mode    				string  否   聚合方式，枚举值：n：不聚合 r：按规则聚合，i：智能聚合
 * event_metric_info_json   string  否  告警指标信息json字符
 */
public class ActiveIncident {

    private static final Logger log = LoggerFactory.getLogger(ActiveIncident.class);

    public static final String[] SELECTABLE_ATTRS = new String[]{
            "title",
            "severity"
    };

    private String incidentId;
    private String title;

    private String description;
    private String impact;
    private String rootCause;
    private String resolution;

    // 告警集成源 ID
    private Long datasourceId;

    // 严重程度
    private String severity;
    // 故障状态
    private String status;
    // 处理进度
    private String progress;

    // 触发时间，Unix 秒时间戳
    private long startTime = 0;
    // 最新事件时间，关联告警中的最新事件推送时间，Unix 秒时间戳，默认为 0
    private long lastTime = 0;
    // 恢复时间，关联的告警全部恢复时，故障也会自动恢复，Unix 秒时间戳，默认为 0
    private long recoverTime = 0;
    // 首次认领时间，故障可被多人认领，此时间为最早的认领时间。Unix 秒时间戳，默认为 0
    private long ackTime = 0;
    // 关闭时间, endTime代表故障恢复时间，closeTime代表处理进度的关闭时间，故障恢复时会同时关闭，故障关闭时不影响故障恢复。Unix 秒时间戳，默认为 0
    private long closeTime = 0;
    // 屏蔽截止时间
    private long snoozedBefore;
    // 标签 KV，Key 和 Value 均为字符串。手动创建时无此信息，自动创建时为聚合的第一条告警的标签信息
    private Map<String, String> labels;
    // 关联告警个数, 手动创建的可能为 0
    private long alertCnt;

    // 手动创建/关闭人员ioa or 'system'
    private String creator;
    private String closer;

    private String aggMode;

    private long groupId;
    private String groupName;

    // 指纹, 与首次关联的告警一致
    private String hash;

    private String detailUrl;
    private String[] receivers;
    private String[] responders;

    // 告警相关指标查询信息
    private String eventMetricInfoJson;

    private Long eventBeginTime;

    public ActiveIncident() {}

    public ActiveIncident(AlertEvent event, String mode) {
        this(UidGenerator.genUUID(), event, mode);
    }

    public ActiveIncident(String incidentId, AlertEvent event, String mode) {
        this.incidentId = incidentId;
        if (event != null) {
            this.title = event.getTitle();
            this.description = event.getDescription();

            // Critical 2:Warning 3:Info
            this.severity = event.getSeverity();
            // 1:Critical 2:Warning 3:Info, 0: Ok
            this.status = event.getStatus();

            // triggered, processing, closed
            this.progress = isBlank(event.getProgress()) ? "triggered" : event.getProgress();
            this.startTime = event.getStartTime();
            this.lastTime = event.getLastTime();

            this.groupId = event.getGroupId();
            this.groupName = event.getGroupName();
            this.datasourceId = event.getDatasourceId();
            this.eventMetricInfoJson = event.getEventMetricInfoJson();
            this.eventBeginTime = event.getEventBeginTime();
            this.hash = event.getHash();

            if (event.getLabels() != null) {
                this.labels = event.getLabels();
            }
            if (isNotBlank(mode)) {
                this.aggMode = mode;
            }
//            this.alertCnt++;
        }
    }

    public void setIncidentId(String incidentId) {
        this.incidentId = incidentId;
    }

    public String getIncidentId() {
        return incidentId;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getImpact() {
        return impact;
    }

    public void setImpact(String impact) {
        this.impact = impact;
    }

    public String getRootCause() {
        return rootCause;
    }

    public void setRootCause(String rootCause) {
        this.rootCause = rootCause;
    }

    public String getResolution() {
        return resolution;
    }

    public void setResolution(String resolution) {
        this.resolution = resolution;
    }

    public Long getDatasourceId() {
        return datasourceId;
    }

    public void setDatasourceId(Long datasourceId) {
        this.datasourceId = datasourceId;
    }

    public String getSeverity() {
        return severity;
    }

    public void setSeverity(String severity) {
        this.severity = severity;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getProgress() {
        return progress;
    }

    public void setProgress(String progress) {
        this.progress = progress;
    }

    public long getStartTime() {
        return startTime;
    }

    public void setStartTime(long startTime) {
        this.startTime = startTime;
    }

    public long getLastTime() {
        return lastTime;
    }

    public void setLastTime(long lastTime) {
        this.lastTime = lastTime;
    }

    public long getRecoverTime() {
        return recoverTime;
    }

    public void setRecoverTime(long recoverTime) {
        this.recoverTime = recoverTime;
    }

    public long getAckTime() {
        return ackTime;
    }

    public void setAckTime(long ackTime) {
        this.ackTime = ackTime;
    }

    public long getCloseTime() {
        return closeTime;
    }

    public void setCloseTime(long closeTime) {
        this.closeTime = closeTime;
    }

    public long getSnoozedBefore() {
        return snoozedBefore;
    }

    public void setSnoozedBefore(long snoozedBefore) {
        this.snoozedBefore = snoozedBefore;
    }

    public Map<String, String> getLabels() {
        return labels;
    }

    public void setLabels(Map<String, String> labels) {
        this.labels = labels;
    }

    public long getAlertCnt() {
        return alertCnt;
    }

    public void setAlertCnt(long alertCnt) {
        this.alertCnt = alertCnt;
    }

    public String getCreator() {
        return creator;
    }

    public void setCreator(String creator) {
        this.creator = creator;
    }

    public String getCloser() {
        return closer;
    }

    public void setCloser(String closer) {
        this.closer = closer;
    }

    public String getAggMode() {
        return aggMode;
    }

    public void setAggMode(String aggMode) {
        this.aggMode = aggMode;
    }

    public long getGroupId() {
        return groupId;
    }

    public void setGroupId(long groupId) {
        this.groupId = groupId;
    }

    public String getGroupName() {
        return groupName;
    }

    public void setGroupName(String groupName) {
        this.groupName = groupName;
    }

    public String getHash() {
        return hash;
    }

    public void setHash(String hash) {
        this.hash = hash;
    }

    public String getDetailUrl() {
        return detailUrl;
    }

    public void setDetailUrl(String detailUrl) {
        this.detailUrl = detailUrl;
    }

    public String[] getReceivers() {
        return receivers;
    }

    public void setReceivers(String[] receivers) {
        this.receivers = receivers;
    }

    public String[] getResponders() {
        return responders;
    }

    public void setResponders(String[] responders) {
        this.responders = responders;
    }

    public String getEventMetricInfoJson(){
        return eventMetricInfoJson;
    }
    public void setEventMetricInfoJson(String eventMetricInfoJson){
        this.eventMetricInfoJson = eventMetricInfoJson;
    }
    public void setEventBeginTime(Long eventBeginTime){
        this.eventBeginTime = eventBeginTime;
    }
    public Long getEventBeginTime(){
        return this.eventBeginTime;
    }

    public boolean matches(MatchCondition[] andExp) {
        if (andExp == null || andExp.length == 0) {
            return false;
        }
        Map<String, String> samples =
                ValueExtractor.extractValues(this, Stream.of(andExp).map(MatchCondition::getKey).collect(toList()));

        for (MatchCondition exp : andExp) {
            String key = exp.getKey();
            String[] cvs = exp.getVals();
            if (exp.getOper().equalsIgnoreCase(IN_OPER)) {
                if (!samples.containsKey(key) || !doMatch(samples.get(key), cvs)) {
                    return false;
                }
            } else if (exp.getOper().equalsIgnoreCase(NOTIN_OPER)) {
                if (samples.containsKey(key) && doMatch(samples.get(key), cvs)) {
                    return false;
                }
            }
        }
        return true;
    }

    private boolean doMatch(String sampleVal, String[] cvs) {
        for (String cv : cvs) {
            if (cv.startsWith("/") && cv.endsWith("/")) {
                String regex = cv.substring(1, cv.length() - 1);
                try {
                    if (sampleVal.matches(regex)) {
                        return true;
                    }
                } catch (Exception e) {
                    log.error("Invalid pattern regex: " + cv, e);
                    return false;
                }
            }
            else if (cv.contains("*")) {
                String regex = escapeRegexStr(cv);
                try {
                    if (sampleVal.matches(regex)) {
                        return true;
                    }
                } catch (Exception e) {
                    log.error("Invalid pattern regex: " + regex, e);
                    return false;
                }
            } else {
                if (sampleVal.equals(cv)) {
                    return true;
                }
            }
        }
        return false;
    }

    private String escapeRegexStr(String str) {
        StringBuilder sb = new StringBuilder();
        String[] parts = str.split("\\*", -1);
        for (int i = 0; i < parts.length; i++) {
            if (!parts[i].isEmpty()) {
                sb.append(Pattern.quote(parts[i]));
            }
            if (i < parts.length - 1) {
                sb.append(".*");
            }
        }
        return sb.toString();
    }

    @Override
    public String toString() {
        return "ActiveIncident{" +
                "incidentId='" + incidentId + '\'' +
                ", title='" + title + '\'' +
                ", datasourceId=" + datasourceId +
                ", severity='" + severity + '\'' +
                ", status='" + status + '\'' +
                ", progress='" + progress + '\'' +
                ", startTime=" + startTime +
                ", lastTime=" + lastTime +
                ", recoverTime=" + recoverTime +
                ", ackTime=" + ackTime +
                ", closeTime=" + closeTime +
                ", snoozedBefore=" + snoozedBefore +
                ", labels=" + labels +
                ", alertCnt=" + alertCnt +
                ", creator='" + creator + '\'' +
                ", closer='" + closer + '\'' +
                ", aggMode='" + aggMode + '\'' +
                ", groupId=" + groupId +
                ", groupName='" + groupName + '\'' +
                ", hash='" + hash + '\'' +
                ", detailUrl='" + detailUrl + '\'' +
                ", receivers=" + Arrays.toString(receivers) +
                ", eventMetricInfo=" + eventMetricInfoJson +
                '}';
    }
}
