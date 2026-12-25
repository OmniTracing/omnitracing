package io.omnitracing.alerthub.web.controller.resp;

import lombok.Data;
import lombok.experimental.Accessors;

import java.util.Map;

/**
 * @create 2024/1/18 19:56
 */
@Data
@Accessors(chain = true)
public class HisAlertVO {

    /**
     * 创建时间，数据库记录的创建时间，一般和start_time想同
     */
    private long createdAt;

    /**
     * 更新时间，数据库记录的更新时间，和last_time不同，手动或自动更新告警，该字段都会进行更新
     */
    private long updatedAt;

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
    private Map<String, String> labels;
    private String triggerValue;
}
