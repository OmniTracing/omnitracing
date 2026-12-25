package io.omnitracing.alerthub.common.bo.req;

import lombok.Data;

/**
 * @create 2024/3/25 16:43
 * @description
 */
@Data
public class WechatRobotCallBackBtnValue {

    private String incidentId;

    private Integer snoozeMinute;

}
