package io.omnitracing.alerthub.web.controller.req;

import lombok.Data;

import java.io.Serializable;
import java.util.List;
import java.util.Map;

/**
 * @create 2024/1/17 11:25
 */
@Data
public class IncidentAlertReq extends PageQuery implements Serializable {

    /**
     * 告警ID
     */
    private String incidentid;

}
