package io.omnitracing.alerthub.repository.domain;


import com.baomidou.mybatisplus.annotation.TableName;

@TableName("hub_his_incidents")
public class HisIncidentPO extends BaseEntity {

    private String incidentId;

    private Long groupId;

    private String groupName;

    private Long datasourceId;

    private String title;

    private String description;

    private String hash;

    private int severity;

    private int status;

    private String rootCause;

    private String impact;

    private String resolution;

    private String progress;

    private Long startTime;

    private Long lastTime;

    private Long recoverTime;

    private Long ackTime;

    private Long closeTime;

    private Long alertCnt;

    private String aggrMode;

    private Long snoozedBefore;

    private String labels;

    private String creatorId;

    private String closerId;

    private String detailUrl;

    private String eventMetricInfoJson;

    private Long eventBeginTime;

    public String getIncidentId() {
        return incidentId;
    }

    public void setIncidentId(String incidentId) {
        this.incidentId = incidentId;
    }

    public Long getGroupId() {
        return groupId;
    }

    public void setGroupId(Long groupId) {
        this.groupId = groupId;
    }

    public String getGroupName() {
        return groupName;
    }

    public void setGroupName(String groupName) {
        this.groupName = groupName;
    }

    public Long getDatasourceId() {
        return datasourceId;
    }

    public void setDatasourceId(Long datasourceId) {
        this.datasourceId = datasourceId;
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

    public String getHash() {
        return hash;
    }

    public void setHash(String hash) {
        this.hash = hash;
    }

    public int getSeverity() {
        return severity;
    }

    public void setSeverity(int severity) {
        this.severity = severity;
    }

    public int getStatus() {
        return status;
    }

    public void setStatus(int status) {
        this.status = status;
    }

    public String getRootCause() {
        return rootCause;
    }

    public void setRootCause(String rootCause) {
        this.rootCause = rootCause;
    }

    public String getImpact() {
        return impact;
    }

    public void setImpact(String impact) {
        this.impact = impact;
    }

    public String getResolution() {
        return resolution;
    }

    public void setResolution(String resolution) {
        this.resolution = resolution;
    }

    public String getProgress() {
        return progress;
    }

    public void setProgress(String progress) {
        this.progress = progress;
    }

    public Long getStartTime() {
        return startTime;
    }

    public void setStartTime(Long startTime) {
        this.startTime = startTime;
    }

    public Long getLastTime() {
        return lastTime;
    }

    public void setLastTime(Long lastTime) {
        this.lastTime = lastTime;
    }

    public Long getRecoverTime() {
        return recoverTime;
    }

    public void setRecoverTime(Long recoverTime) {
        this.recoverTime = recoverTime;
    }

    public Long getAckTime() {
        return ackTime;
    }

    public void setAckTime(Long ackTime) {
        this.ackTime = ackTime;
    }

    public Long getCloseTime() {
        return closeTime;
    }

    public void setCloseTime(Long closeTime) {
        this.closeTime = closeTime;
    }

    public Long getAlertCnt() {
        return alertCnt;
    }

    public void setAlertCnt(Long alertCnt) {
        this.alertCnt = alertCnt;
    }

    public String getAggrMode() {
        return aggrMode;
    }

    public void setAggrMode(String aggrMode) {
        this.aggrMode = aggrMode;
    }

    public Long getSnoozedBefore() {
        return snoozedBefore;
    }

    public void setSnoozedBefore(Long snoozedBefore) {
        this.snoozedBefore = snoozedBefore;
    }

    public String getLabels() {
        return labels;
    }

    public void setLabels(String labels) {
        this.labels = labels;
    }

    public String getCreatorId() {
        return creatorId;
    }

    public void setCreatorId(String creatorId) {
        this.creatorId = creatorId;
    }

    public String getCloserId() {
        return closerId;
    }

    public void setCloserId(String closerId) {
        this.closerId = closerId;
    }

    public String getDetailUrl() {
        return detailUrl;
    }

    public void setDetailUrl(String detailUrl) {
        this.detailUrl = detailUrl;
    }

    public String getEventMetricInfoJson() {
        return eventMetricInfoJson;
    }
    public void setEventMetricInfoJson(String eventMetricInfoJson) {
        this.eventMetricInfoJson = eventMetricInfoJson;
    }

    public void setEventBeginTime(Long eventBeginTime){
        this.eventBeginTime = eventBeginTime;
    }
    public Long getEventBeginTime(){
        return this.eventBeginTime;
    }
}
