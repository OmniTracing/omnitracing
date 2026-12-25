package io.omnitracing.alerthub.web.controller.req;

import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * @create 2024/1/2 20:18
 * @description 策略分配编辑VO
 */
@Data
public class DispatchStrategyConfig {

    /**
     * 策略的执行顺序
     */
    private Integer orderNo;

    /**
     * 业务组别id
     */
    private Integer groupId;

    /**
     * 用户id
     */
    private Long userId;

    /**
     * 策略id
     */
    private Long strategyId;

    /**
     * 策略名称
     */
    private String strategyName;

    /**
     * 策略描述
     */
    private String strategyRemark;

    /**
     * 策略状态
     * @see io.omnitracing.alerthub.common.enums.AlertStrategyStatusEnum
     */
    private Integer status;

    /**
     * 生效时间配置
     */
    private List<DayOfWeekEditItemVO> dayOfWeekEditItemList;

    /**
     * 自定义故障匹配条件
     * 不同的list之间是或关系，最内层list内部的多个条件是与关系
     */
    private List<List<AlertDispatcherRuleItemVO>> alertDispatcherRuleItemList;

    /**
     * 模版id
     */
    private long templateId;

    /**
     * 分派环节配置
     */
    private List<DispatchStepsConfig> alertDispatcherUpgradeReqList;

    /**
     * 前端请求的上下文，方便前端ui展示使用
     */
    private Map<String,Object> contextMap;

    /**
     * 策略类型：1-全局策略，2-指定告警规则策略
     * @see io.omnitracing.alerthub.common.enums.AlertStrategyTypeEnum
     */
    private Integer type;

    public List<DispatchStepsConfig> getStepsConfigs() {
        return this.alertDispatcherUpgradeReqList;
    }

}
