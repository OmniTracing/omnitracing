package io.omnitracing.alerthub.model;

import lombok.Data;

import java.util.Date;
import java.util.List;
import java.util.Map;

@Data
public class HisAlertResponse {

    private String alertId;

    private Long groupId;

    private String groupName;

    private String title;

    private String description;

    private Long datasourceId;

    private String datasourceName;

    private String datasourceType;

    private String severity;

    private String status;

    private String progress;

    private long startTime;

    private long lastTime;

    private long recoverTime;

    private long closeTime;


    private String incidentId;

    private String incidentTitle;

    private long event_cnt;

    private List<Object> events;

    private Map<String, String> labels;


    private Date createAt;

    private Date updateAt;

}
