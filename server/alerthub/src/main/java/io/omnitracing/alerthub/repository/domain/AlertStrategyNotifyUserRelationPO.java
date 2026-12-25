package io.omnitracing.alerthub.repository.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.omnitracing.alerthub.common.enums.DispatcherTypeEnum;
import io.omnitracing.alerthub.common.enums.AlertChannelEnum;
import lombok.Data;

/**
 * @create 2023/12/27 16:37
 * @description
 */
@TableName("hub_alert_strategy_notify_user_relation")
@Data
public class AlertStrategyNotifyUserRelationPO extends BaseEntity{

    @TableId(type = IdType.AUTO)
    private Long id;
    /**
     * 策略id
     */
    private Long strategyId;

    /**
     * 用户id
     */
    private Long userId;

    /**
     * 等级
     */
    private Integer level;

    /**
     * 故障超时时间 分钟
     */
    private Integer handleTimeLimit;

    /**
     * 分派类型
     * @see DispatcherTypeEnum
     */
    private Integer dispatcherType;

    /**
     * 通知渠道
     * @see AlertChannelEnum
     */
    private Integer alertChannel;

    /**
     * 告警升级类型
     * @see io.omnitracing.alerthub.common.enums.AlertUpgradeTypeEnum
     */
    private Integer alertUpgradeType;
}
