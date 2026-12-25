package io.omnitracing.alerthub.async.event;

import io.omnitracing.alerthub.web.controller.req.DispatchStrategyConfig;
import lombok.Data;

import java.time.Instant;

/**
 * @create 2024/1/17 18:14
 * @description 延迟回调
 */
@Data
public class NotifyUpgradeDelayEvent implements Event {

    private long groupId;

    /**
     * 故障id
     */
    private String incidentId;

    /**
     * 上次分派等级
     */
    private Integer currentLevel;

    /**
     * 上次处理时间
     */
    private long timestamp;

    /**
     * 故障触发时命中的分派执行策略
     */
    private DispatchStrategyConfig dispatcherStrategyConfig;

    /**
     * 告警通知模板id
     */
    private long notifyTemplateId;

    /**
     * 告警通知模版转换脚本
     */
    private String notifyTransformRule;

    public NotifyUpgradeDelayEvent(long groupId, String incidentId, DispatchStrategyConfig dispatcherStrategyConfig, Integer currentLevel,
                                   long notifyTemplateId, String notifyTransformRule) {
        this.groupId = groupId;
        this.incidentId = incidentId;
        this.currentLevel = currentLevel;
        this.timestamp = Instant.now().getEpochSecond();
        this.dispatcherStrategyConfig = dispatcherStrategyConfig;
        this.notifyTemplateId = notifyTemplateId;
        this.notifyTransformRule = notifyTransformRule;
    }
}
