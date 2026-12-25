package io.omnitracing.alerthub.common.bo.resp.phone;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.util.List;

/**
 * @date 2025/12/26
 * @description 语音告警电话结果
 */
@Data
public class PhoneCalledTaskRespBO {

    @JsonProperty("ParentStatusMsg")
    private String parentStatusMsg;

    @JsonProperty("ChildStatusMsg")
    private String childStatusMsg;

    @JsonProperty("ParentStatus")
    private String parentStatus;

    @JsonProperty("ChildStatus")
    private String childStatus;

    @JsonProperty("MsgId")
    private String msgId;

    @JsonProperty("Detail")
    private List<List<PhoneCalledDetailRespBO>> detail;

}
