package io.omnitracing.alerthub.web.controller.resp;

import io.omnitracing.alerthub.web.controller.req.N9eAlertRsp;
import lombok.Data;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Data
public class IncidentInfoVO implements Serializable {

    private String incidentId;
    private long startTime;
    private long endTime;
    private long lastTime;
    private long ackTime;
    private long closeTime;
    private boolean snoozed = false;
    private long snoozedBefore;
    private String status;
    private String progress;
    private String severity;
    private String creatorId;
    private String closerId;

    private Long alertCnt;
    private String title;
    private String description;
    private String impact;
    private String rootCause;
    private String resolution;

    private Map<String, String> labels;
    private Long groupId;
    private String groupName;

    private Long datasourceId;
    private String datasourceType;
    private String hash;
    private String aggMode; //  i / p / n

    private Object assignedTo;
    private List<Responder> responders = new ArrayList<>();
    private List<N9eAlertRsp.EventMetricInfo> eventMetricInfos;
    private Long eventBeginTime;

    private boolean hasAnalysisSummary;

    public void addResponder(Responder responder) {
        responders.add(responder);
    }

    public static class Responder {

        private String responderId;

        private Long assignedAt;

        private Long ackAt;

        public Responder(String responderId, Long assignedAt, Long ackAt) {
            this.responderId = responderId;
            this.assignedAt = assignedAt;
            this.ackAt = ackAt;
        }

        public String getResponderId() {
            return responderId;
        }

        public void setResponderId(String responderId) {
            this.responderId = responderId;
        }

        public Long getAssignedAt() {
            return assignedAt;
        }

        public void setAssignedAt(Long assignedAt) {
            this.assignedAt = assignedAt;
        }

        public Long getAckAt() {
            return ackAt;
        }

        public void setAckAt(Long ackAt) {
            this.ackAt = ackAt;
        }
    }

}
