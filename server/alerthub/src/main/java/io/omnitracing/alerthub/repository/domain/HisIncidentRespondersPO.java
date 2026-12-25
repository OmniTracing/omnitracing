package io.omnitracing.alerthub.repository.domain;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("hub_his_incident_responders")
public class HisIncidentRespondersPO extends BaseEntity {

    /**
     * 故障 ID
     */
    private String incidentId;

    /**
     * 认领人 ID
     */
    private String responderId;

    /**
     * 指派时间, 秒时间戳
     */
    private Long assignedAt;

    /**
     * 故障认领时间, 秒时间戳
     */
    private Long ackAt;

    /**
     * 故障关闭时间，秒时间戳
     */
    private Long closeAt;

}
