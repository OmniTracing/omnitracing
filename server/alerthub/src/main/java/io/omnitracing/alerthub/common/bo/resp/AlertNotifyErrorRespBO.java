package io.omnitracing.alerthub.common.bo.resp;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * @date 2025/3/4
 * @description 告警通知异常错误实体类
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AlertNotifyErrorRespBO {

    /**
     * 通知失败的用户
     */
    private List<String> failReceivers = new ArrayList<>();

    /**
     * 通知渠道
     */
    private Integer alertChannel;

    /**
     * 通知异常的错误码 -企业微信code/内部rpc服务code
     */
    private String alertErrorCode;
}
