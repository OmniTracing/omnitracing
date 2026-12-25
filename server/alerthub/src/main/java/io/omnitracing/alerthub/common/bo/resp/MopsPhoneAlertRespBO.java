package io.omnitracing.alerthub.common.bo.resp;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import static io.omnitracing.alerthub.common.constants.AlertDispatcherConstants.MOPS_PHONE_CALL_SUCCESS_CODE;

/**
 * @create 2024/12/2 17:26
 * @description q音运维那边的神舟电话通知响应BO
 */
@Data
public class MopsPhoneAlertRespBO {

    private String info;

    @JsonProperty(value = "task_id")
    private String taskId;

    private Integer code;

    public boolean isSuccess() {
        return this.getCode() != null && this.getCode().equals(MOPS_PHONE_CALL_SUCCESS_CODE);
    }
}
