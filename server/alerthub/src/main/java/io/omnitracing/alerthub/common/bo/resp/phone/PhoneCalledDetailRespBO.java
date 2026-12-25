package io.omnitracing.alerthub.common.bo.resp.phone;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.util.List;

/**
 * @date 2025/12/26
 * @description 语音通知结果BO
 */
@Data
public class PhoneCalledDetailRespBO {

    /**
     * 电话告警人
     */
    @JsonProperty("ReceiverName")
    private String receiverName;

    /**
     * 告警记录
     */
    @JsonProperty("CallLog")
    private List<PhoneCallLogRespBO> callLog;

    /**
     * 告警状态更新时间
     */
    @JsonProperty("StatusUpdateTime")
    private String StatusUpdateTime;

    /**
     * 告警状态文案
     */
    @JsonProperty("StatusMsg")
    private String StatusMsg;

    /**
     * 告警状态
     */
    @JsonProperty("Status")
    private Integer Status;
}


