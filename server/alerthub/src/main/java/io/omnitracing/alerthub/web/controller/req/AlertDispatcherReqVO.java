package io.omnitracing.alerthub.web.controller.req;

import lombok.Data;

import java.util.List;

/**
 * @create 2024/1/2 20:05
 * @description 策略分配请求vo
 */
@Data

public class AlertDispatcherReqVO {

    /**
     * 用户id
     */
    private Long userId;

    /**
     * 组比id
     */
    private Long groupId;

    /**
     * 策略id
     */
    private Long strategyId;

    /**
     * 多个策略id组合
     */
    private List<Long> strategyIdList;

    /**
     * @see io.omnitracing.alerthub.common.enums.AlertStrategyStatusEnum
     */
    private Integer status;

    /**
     * 策略类型：1-全局策略，2-指定告警规则策略
     * @see io.omnitracing.alerthub.common.enums.AlertStrategyTypeEnum
     */
    private Integer type;

    /**
     * 故障处理状态
     * @see io.omnitracing.alerthub.common.enums.AlertHandleStatusEnum
     */
    private Integer handleStatus;

    /**
     * 故障id
     */
    private String incidentId;
}
