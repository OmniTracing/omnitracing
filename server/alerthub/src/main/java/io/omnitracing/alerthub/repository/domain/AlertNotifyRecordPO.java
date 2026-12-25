package io.omnitracing.alerthub.repository.domain;

import com.baomidou.mybatisplus.annotation.TableName;
import io.omnitracing.alerthub.common.enums.NotifyTypeEnum;
import lombok.Data;

/**
 * @date 2025/5/16
 * @description 告警通知记录
 */
@Data
@TableName("hub_alert_notify_record")
public class AlertNotifyRecordPO extends BaseEntity{

    /**
     * 故障id
     */
    private String incidentId;

    /**
     * 告警渠道集合
     */
    private String alertChannels;

    /**
     * 群聊通知url集合
     */
    private String groupNotifySet;

    /**
     * 重试次数
     */
    private Integer retryTimes;

    /**
     * 通知类型
     * @see NotifyTypeEnum
     */
    private String notifyType;

    /**
     * 私聊通知人集合
     */
    private String singleNotifySet;

    /**
     * 告警使用的模版id
     */
    private Long templateId;

    /**
     * 通知结果
     */
    private String notifyResult;

    /**
     * 发送通知的批次id
     */
    private Long batchId;

}
