package io.omnitracing.alerthub.common.bo.req;

import com.alibaba.fastjson.annotation.JSONField;
import lombok.Data;

import java.util.List;

/**
 * @create 2024/1/23 11:43
 * @description
 */
@Data
public class RobotNotifyBtnReqBO {

    @JSONField(name = "callback_id")
    private String callBackId;

    private List<RobotNotifyBtnItemReqBO> actions;
}
