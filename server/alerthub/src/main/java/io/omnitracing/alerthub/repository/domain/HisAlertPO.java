package io.omnitracing.alerthub.repository.domain;

import com.baomidou.mybatisplus.annotation.TableName;
import io.omnitracing.alerthub.common.enums.IncidentProgressEnum;
import lombok.Data;
import lombok.experimental.Accessors;

@TableName("hub_his_alerts")
@Data
@Accessors(chain = true)
public class HisAlertPO extends BaseEntity {

    private String alertId;

    private Long groupId;

    private String groupName;

    private Long datasourceId;

    private String datasourceRefId;

    private String title;

    private String description;

    private String hash;

    private String incidentId;

    private Integer severity;

    private Integer status;

    private String responderId;

    /**
     * 进度
     * @see IncidentProgressEnum
     */
    private String progress;

    private Integer isRecovered;

    private Long startTime;
    private Long recoverTime;
    private Long lastTime;
    private Long closeTime;

    private Long eventCnt;
    private String labels;
    private String triggerValue;
    private String eventMetricInfoJson;
    private Long eventBeginTime;

}
