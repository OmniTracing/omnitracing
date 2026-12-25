package io.omnitracing.alerthub.repository.domain;


import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.util.Date;

/**
 * @create 2023/12/27 10:27
 * @description 告警策略配置类
 */
@TableName("hub_alert_strategy_config")
@Data
public class AlertStrategyConfigPO extends BaseEntity{

    @TableId(type = IdType.AUTO)
    private Long id;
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
     * 备注
     */
    private String strategyRemark;

    /**
     * 策略脚本
     */
    private String strategyScript;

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

    /**
     * 每次更新策略，都保存请求参数，方便回显展示用
     * TODO 这东西竟然是视图层对象json.... @see AlertDispatcherEditReqVO
     */
    private String extJson;

    private Date updateAt;

    private String updateBy;

}
