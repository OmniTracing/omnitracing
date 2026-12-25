package io.omnitracing.alerthub.web.controller.resp;

import lombok.Data;

/**
 * @create 2024/1/2 19:59
 * @description 告警策略响应vo
 */
@Data
public class AlertStrategyConfigRespVO {

    /**
     * 组别id
     */
    private Long groupId;
    /**
     * 策略id
     */
    private Long strategyId;

    /**
     * 绑定的告警模版id
     */
    private Long templateId;
    /**
     * 策略名称
     */
    private String strategyName;

    /**
     * 策略备注
     */
    private String strategyRemark;

    /**
     * 状态
     * @see io.omnitracing.alerthub.common.enums.AlertStrategyStatusEnum
     */
    private Integer status;

    /**
     * 策略类型：1-全局策略，2-指定告警规则策略
     * @see io.omnitracing.alerthub.common.enums.AlertStrategyTypeEnum
     */
    private Integer type;

    /**
     * 策略执行顺序
     */
    private Integer orderNo;

    private String updateAt;

    private String updateBy;

}
