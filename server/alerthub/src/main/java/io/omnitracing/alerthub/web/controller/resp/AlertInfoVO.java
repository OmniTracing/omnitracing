package io.omnitracing.alerthub.web.controller.resp;

import io.omnitracing.alerthub.web.controller.req.N9eAlertRsp;
import lombok.Data;

import java.util.Date;
import java.util.List;
import java.util.Map;

/**
 * @create 2024/1/19 11:12
 */
@Data
public class AlertInfoVO {

    protected Date createAt;

    protected String createBy;

    protected Date updateAt;

    protected String updateBy;

    private String alertId;

    private Long groupId;

    private String groupName;

    private Long datasourceId;

    private String datasourceRefId;

    private String title;

    private String description;

    private String hash;

    private String incidentId;

    private String severity;

    private String status;

    private String responderId;

    private String progress;

    private int isRecovered;

    private long startTime;
    private long recoverTime;
    private long lastTime;
    private long closeTime;

    private long eventCnt;

    /**
     * 标签
     */
    private Map<String,String> labels;

    /**
     * 触发值
     */
    private String triggerValue;

    /**
     * 告警事件
     */
    private List<AlertEventVO> events;


    /**
     * 故障信息
     */
    private IncidentInfoVO incident;

    private List<N9eAlertRsp.EventMetricInfo> eventMetricInfoJson;

    private Long eventBeginTime;

}
