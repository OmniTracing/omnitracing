package io.omnitracing.alerthub.web.controller.req;

import io.omnitracing.alerthub.common.enums.AlertChannelEnum;
import lombok.Data;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * @create 2024/1/3 15:10
 * @description 告警分派-升级后的关联人
 */
@Data
public class DispatchStepsConfig {
    /**
     * 告警策略绑定的用户id
     */
    private List<Long> userIdList;

    /**
     * 告警策略绑定的组别id
     */
    private List<Long> groupIdList;

    /**
     * 告警策略绑定的值班id
     */
    private List<Long> scheduleIdList;

    /**
     * 故障超时时间 分钟
     */
    private Integer handleTimeLimit;

    /**
     * 是否开启智能分派
     */
    private boolean smart;

    /**
     * 故障处理类型
     * @see io.omnitracing.alerthub.common.enums.AlertUpgradeTypeEnum
     */
    private Integer alertUpgradeType;

    /**
     * 通知渠道
     * @see AlertChannelEnum
     */
    private Set<Integer> alertChannelList = new HashSet<>();

    // 兼容历史逻辑, 默认为true
    private boolean viaPersonal = true;
    // 根据不同严重级别区分通道
    private Set<Integer> criticalChannels = new HashSet<>();
    private Set<Integer> warningChannels = new HashSet<>();
    private Set<Integer> infoChannels = new HashSet<>();

    // 以群聊方式通知
    private boolean viaGroup = false;
    // 群聊通知配置
    private List<GroupChatConfig> groupChatList = new ArrayList<>();

    @Data
    public static class GroupChatConfig {
        /**
         * 渠道类型
         * @see AlertChannelEnum
         */
        private Integer channelType;

        private String webhookOrToken;

        // 别名
        private String alias;

        // 开启 @ 指派人
        private boolean enableAt;

        @Override
        public String toString() {
            return "GroupChatConfig{" +
                    "channelType=" + channelType +
                    ", webhookOrToken='" + webhookOrToken + '\'' +
                    ", alias='" + alias + '\'' +
                    ", enableAt=" + enableAt +
                    '}';
        }
    }


}
