package io.omnitracing.alerthub.common.bo.resp;

import com.alibaba.fastjson.annotation.JSONField;
import io.omnitracing.alerthub.common.constants.AlertDispatcherConstants;
import lombok.Data;

/**
 * @create 2024/1/22 20:02
 * @description 企业微信机器人通知接口响应类
 */
@Data
public class WeWorkRobotNotifyRespBO {

    @JSONField(name = "errcode")
    private Integer errCode;
    @JSONField(name = "errmsg")
    private String errMsg;

    public boolean isSuccess() {
        return AlertDispatcherConstants.SUCCESS_WEWORK_ROBOT_MSG.equals(this.errMsg)
                && AlertDispatcherConstants.SUCCESS_WEWORK_ROBOT_CODE.equals(this.errCode);
    }
}
