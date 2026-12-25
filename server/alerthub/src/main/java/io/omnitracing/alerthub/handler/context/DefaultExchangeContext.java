package io.omnitracing.alerthub.handler.context;

import io.omnitracing.alerthub.async.EventBus;
import io.omnitracing.alerthub.async.event.AlertEvent;
import io.omnitracing.alerthub.cache.CacheManager;
import io.omnitracing.alerthub.cache.object.ActiveIncident;
import io.omnitracing.alerthub.handler.selector.LabelSelector;
import io.omnitracing.alerthub.web.controller.req.DispatchStrategyConfig;

import java.util.Map;

import static com.google.common.base.Preconditions.checkNotNull;

public class DefaultExchangeContext implements ExchangeContext {

    private AlertEvent event;

    private Map<String, String> customLabels;

    private CacheManager cacheManager;

    private EventBus eventBus;

    private LabelSelector labelSelector;

    private ActiveIncident incident;

    private boolean needNotify = true;

    private DispatchStrategyConfig dispatchStrategy;

    @Override
    public ActiveIncident getIncident() {
        return incident;
    }

    @Override
    public boolean needNotify() {
        return this.needNotify;
    }

    @Override
    public void turnOffNotify() {
        this.needNotify = false;
    }

    @Override
    public void setDispatchStrategy(DispatchStrategyConfig strategy) {
        this.dispatchStrategy = strategy;
    }

    @Override
    public DispatchStrategyConfig getDispatchStrategy() {
        return this.dispatchStrategy;
    }

    @Override
    public void setIncident(ActiveIncident incident) {
        this.incident = incident;
    }

    @Override
    public AlertEvent getEvent() {
        return this.event;
    }

    @Override
    public Map<String, String> getCustomLabels() {
        return this.customLabels;
    }

    @Override
    public EventBus getEventBus() {
        return this.eventBus;
    }

    @Override
    public CacheManager getCacheManager() {
        return this.cacheManager;
    }

    @Override
    public LabelSelector getLabelSelector() {
        return this.labelSelector;
    }

    @Override
    public boolean isDisposed() {
        return false;
    }

    public static class Builder {

        private final DefaultExchangeContext production = new DefaultExchangeContext();

        public Builder(AlertEvent event) {
            checkNotNull(event, "event must not be null");
            this.production.event = event;
        }

        public Builder withCacheManager(CacheManager cacheManager) {
            production.cacheManager = cacheManager;
            return this;
        }

        public Builder withEventBus(EventBus eventBus) {
            production.eventBus = eventBus;
            return this;
        }

        public Builder withLabelSelector(LabelSelector labelSelector) {
            production.labelSelector = labelSelector;
            return this;
        }

        public Builder withCustomLabels(Map<String, String> labels) {
            production.customLabels = labels;
            return this;
        }

        public DefaultExchangeContext build() {

            return production;
        }
    }

}
