package io.omnitracing.alerthub.common.bo.resp.phone;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

/**
 * @date 2025/12/26
 * @description 语音告警详情记录
 */
@Data
public class PhoneCallLogRespBO {

    @JsonProperty("CallStatus")
    private Integer callStatus;

    @JsonProperty("CallTime")
    private String callTime;

    @JsonProperty("CallStatusMsg")
    private String callStatusMsg;

}
