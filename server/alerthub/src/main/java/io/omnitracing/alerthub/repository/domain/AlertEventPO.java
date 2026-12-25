package io.omnitracing.alerthub.repository.domain;

import com.baomidou.mybatisplus.annotation.TableName;
import io.omnitracing.alerthub.DatasourceEnum;
import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 最基础的告警事件, AlertEvent 1:n HistAlert 1:n HistIncident
 */
@Data
@Accessors(chain = true)
@TableName("hub_his_alert_events")
public class AlertEventPO extends BaseEntity {

    private Long groupId;
    private Long datasourceId;

    /**
     * 告警源类型
     * @see DatasourceEnum
     */
    private String datasourceType;

    private String title;
    private String description;

    /**
     * 关联告警ID
     */
    private String alertId;

    private String hash;
    private Integer status;
    private Integer severity;
    private Long eventTime;
    private String labels;

}
