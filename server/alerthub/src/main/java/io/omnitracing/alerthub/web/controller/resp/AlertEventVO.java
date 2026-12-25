package io.omnitracing.alerthub.web.controller.resp;

import lombok.Data;

import java.util.Map;

/**
 * @create 2024/1/17 17:10
 */
@Data
public class AlertEventVO {

    /**
     * 事件ID
     */
    private String eventId;

    private Long groupId;
    private Long datasourceId;
    private String title;
    private String description;

    /**
     * 关联告警ID
     */
    private String alertId;

    private String hash;
    private String status;
    private String severity;
    private Long eventTime;

    /**
     * 标签
     */
    private Map<String, String> labels;

}
