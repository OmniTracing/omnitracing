package io.omnitracing.alerthub.common.bo.req;


import io.omnitracing.alerthub.common.enums.NotifyTypeEnum;
import io.omnitracing.alerthub.common.enums.AlertChannelEnum;
import io.omnitracing.alerthub.web.controller.req.DispatchStepsConfig;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Set;

/**
 * @create 2023/12/22 10:49
 * @description
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class AlertNotifyReqBO {

    /**
     * 故障id
     */
    private String incidentId;

    /**
     * 接收人合集
     */
    private List<String> receivers;

    /**
     * 单聊通知渠道
     * @see AlertChannelEnum
     */
    private Set<Integer> singleChannelSet;

    /**
     * 群聊通知渠道
     * @see AlertChannelEnum
     */
    private List<DispatchStepsConfig.GroupChatConfig> groupChannelList;

    /**
     * 通知模版id，统计使用
     */
    private Long templateId;

    /**
     * 消息通知内容
     */
    private String notifyContent;

    /**
     * 是否展示按钮,目前只有企业微信的私聊/群聊通知方式有用
     */
    private boolean showBtn;

    /**
     * 通知类型
     * @see NotifyTypeEnum
     */
    private NotifyTypeEnum notifyType;

    private boolean recordLog = true;

    /**
     * 故障严重等级
     */
    private String severity;

    /**
     * 通知批次号id
     */
    private Long batchId;

    /**
     * 重试次数
     */
    private Integer retryTimes = 0;

}
