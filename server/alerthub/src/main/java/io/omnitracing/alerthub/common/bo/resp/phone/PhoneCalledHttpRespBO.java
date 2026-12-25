package io.omnitracing.alerthub.common.bo.resp.phone;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

/**
 * @date 2025/12/26
 * @description 电话告警http请求响应体
 */
@Data
public class PhoneCalledHttpRespBO {

    @JsonProperty("Ret")
    private Integer ret;
    @JsonProperty("ErrMsg")
    private String errMsg;
    @JsonProperty("Data")
    private PhoneCalledTaskRespBO data;
}
