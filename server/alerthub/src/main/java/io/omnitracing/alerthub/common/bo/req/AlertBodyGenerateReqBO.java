package io.omnitracing.alerthub.common.bo.req;

import io.omnitracing.alerthub.common.enums.NotifyTypeEnum;
import lombok.Builder;
import lombok.Data;

import java.util.Map;

/**
 * @date 2025/12/15
 * @description 告警请求体BO
 */
@Data
@Builder
public class AlertBodyGenerateReqBO {

    /**
     * 请求模版
     */
    private long templateId;

    /**
     * 请求内容参数
     */
    private Map<String,Object> contentMap;

    /**
     * 告警类型
     */
    private NotifyTypeEnum notifyType;
}
