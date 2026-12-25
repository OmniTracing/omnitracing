package io.omnitracing.alerthub.handler.context;

import io.omnitracing.alerthub.async.EventBus;
import io.omnitracing.alerthub.async.event.AlertEvent;
import io.omnitracing.alerthub.cache.CacheManager;
import io.omnitracing.alerthub.cache.object.ActiveIncident;
import io.omnitracing.alerthub.handler.selector.LabelSelector;
import io.omnitracing.alerthub.web.controller.req.DispatchStrategyConfig;

import java.util.Map;

public interface ExchangeContext {

    AlertEvent getEvent();

    Map<String, String> getCustomLabels();

    EventBus getEventBus();

    CacheManager getCacheManager();

    LabelSelector getLabelSelector();

    boolean isDisposed();

    void setIncident(ActiveIncident incident);

    /**
     * 获取关联的活跃故障
     */
    ActiveIncident getIncident();

    /**
     * 是否需要进行通知
     */
    boolean needNotify();

    /**
     * 关闭通知
     * 
     */
    void turnOffNotify();

    /**
     * 分派策略
     */
    void setDispatchStrategy(DispatchStrategyConfig strategy);

    DispatchStrategyConfig getDispatchStrategy();
}
