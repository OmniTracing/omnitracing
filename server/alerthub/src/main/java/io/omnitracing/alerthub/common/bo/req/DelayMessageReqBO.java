package io.omnitracing.alerthub.common.bo.req;

import lombok.Data;

/**
 * @create 2024/1/18 11:09
 * @description 延迟消息请求BO
 */
@Data
public class DelayMessageReqBO {

    /**
     * 延迟消息code类型
     * @see io.omnitracing.alerthub.common.enums.DelayMessageTypeEnum
     */
    private int code;

    /**
     * 延迟时间 单位秒
     */
    private long delaySeconds;

    /**
     * 具体消息结构体
     */
    private String messageBody;

}
