package io.omnitracing.alerthub.repository.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.util.Date;

/**
 * @create 2023/12/27 20:52
 * @description
 */
@TableName("alert_record")
@Data
public class AlertRecordPO {

    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 故障id
     */
    private String incidentId;

    /**
     * 策略id
     */
    private Long strategyId;

    /**
     * 告警的内容
     */
    private String alertContent;

    /**
     * 业务组id
     */
    private Long groupId;

    /**
     * 通知等级（如果超过一定次数没有处理，次数就会提升）
     */
    private Integer level;

    /**
     * 处理状态
     * @see io.omnitracing.alerthub.common.enums.AlertHandleStatusEnum
     */
    private Integer handleStatus;

    /**
     * 升级类型
     * @see io.omnitracing.alerthub.common.enums.AlertUpgradeTypeEnum
     */
    private Integer upgradeType;

    /**
     * 通知渠道
     */
    private Integer alertChannel;

    /**
     * 处理人用户id
     */
    private Long handleUserId;

    /**
     * 下次发生故障时间
     */
    private Date nextNotifyTime;

    private Date createAt;

    private String createBy;

    private Date updateAt;

    private String updateBy;
}
