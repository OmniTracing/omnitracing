package io.omnitracing.alerthub.async.event;

import io.omnitracing.alerthub.common.bo.req.AlertNotifyReqBO;
import lombok.Data;

/**
 * @create 2024/12/3 10:48
 * @description 告警重试延迟消息事件
 */
@Data
public class AlertRetryDelayEvent implements Event {

    /**
     * 告警重试消息体
     */
    private AlertNotifyReqBO retryNotifyBO;

}
