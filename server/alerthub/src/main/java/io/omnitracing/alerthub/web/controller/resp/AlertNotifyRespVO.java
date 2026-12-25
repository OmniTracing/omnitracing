package io.omnitracing.alerthub.web.controller.resp;

import io.omnitracing.alerthub.common.bo.resp.AlertNotifyRespBO;
import lombok.Data;

import java.util.List;

/**
 * @date 2025/12/23
 * @description 告警通知结果VO
 */
@Data
public class AlertNotifyRespVO {

    /**
     * 故障id
     */
    private String incidentId;

    /**
     * 通知结果
     */
    private List<AlertNotifyRespBO> alertNotifyRespBOList;

    /**
     * 通知类型
     */
    private String notifyType;
}
