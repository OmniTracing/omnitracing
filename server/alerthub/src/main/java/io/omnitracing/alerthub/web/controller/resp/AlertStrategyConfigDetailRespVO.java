package io.omnitracing.alerthub.web.controller.resp;

import io.omnitracing.alerthub.web.controller.req.AlertDispatcherRuleItemVO;
import io.omnitracing.alerthub.web.controller.req.DispatchStepsConfig;
import io.omnitracing.alerthub.web.controller.req.DayOfWeekEditItemVO;
import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * @create 2024/1/2 19:59
 * @description 告警策略响应vo
 */
@Data
public class AlertStrategyConfigDetailRespVO {


    /**
     * 组别id
     */
    private Long groupId;

    private Long userId;

    /**
     * 顺序
     */
    private Integer orderNo;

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

    private List<DispatchStepsConfig> alertDispatcherUpgradeReqList;

    /**
     * 前端请求的上下文，方便前端ui展示使用
     */
    private Map<String,Object> contextMap;
}
