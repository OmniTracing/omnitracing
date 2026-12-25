package io.omnitracing.alerthub.handler.context;

import io.omnitracing.alerthub.async.EventBus;
import io.omnitracing.alerthub.async.event.AlertEvent;
import io.omnitracing.alerthub.cache.CacheManager;
import io.omnitracing.alerthub.handler.selector.LabelSelector;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class ExchangeContextFactory {

    private final CacheManager      cacheManager;
    private final EventBus          eventBus;
    private final LabelSelector     labelSelector;

    public ExchangeContextFactory(CacheManager cacheManager,
                                  EventBus eventBus,
                                  LabelSelector labelSelector) {
        this.cacheManager = cacheManager;
        this.eventBus = eventBus;
        this.labelSelector = labelSelector;
    }

    public ExchangeContext createExchangeContext(AlertEvent event, Map<String, String> customLabels) {
        DefaultExchangeContext.Builder builder = createDefaultExchangeContextBuilder(event)
                .withEventBus(eventBus)
                .withCacheManager(cacheManager)
                .withLabelSelector(labelSelector)
                .withCustomLabels(customLabels);
        return builder.build();
    }

    protected DefaultExchangeContext.Builder createDefaultExchangeContextBuilder(AlertEvent event) {
        return new DefaultExchangeContext.Builder(event);
    }

}
