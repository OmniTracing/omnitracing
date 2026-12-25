package io.omnitracing.alerthub.async;

import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.LoadingCache;
import com.google.common.reflect.TypeToken;
import io.omnitracing.alerthub.async.event.Event;
import io.omnitracing.alerthub.common.bo.req.CommonRequestBO;
import io.omnitracing.alerthub.common.enums.WebRequestContextEnum;
import io.omnitracing.alerthub.config.interceptor.WebRequestContext;
import io.omnitracing.alerthub.util.SubscriberRegistryUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Executor;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/**
 * TODO 需要支持多listeners
 */
@Component
@Slf4j
public class DefaultEventBus implements ApplicationContextAware, EventBus {

    /**
     * 核心线程数（默认线程数）
     */
    @Value("${eventBus.thread.corePoolSize:10}")
    private int corePoolSize;

    @Value("${eventBus.thread.maxPoolSize:10}")
    private int maxPoolSize;

    @Value("${eventBus.thread.workQueueSize:100}")
    private int workQueueSize;

    /**
     * 线程池
     */
    private Executor executor;

    /**
     * 消息订阅者
     */
    private final Map<Class<?>, List<SubscriberRegistryUtils.Subscriber>> eventListenersMap;

    private LoadingCache<Object, Set<Class<?>>> cache;

    public DefaultEventBus() {
        eventListenersMap = new HashMap<>();
        // 通过SPI拉取订阅者
//        SpiServiceRegistry spiServiceRegistry = new SpiServiceRegistry();
//        Collection<EventListener> subscribers =
//                spiServiceRegistry.lookupProviders(EventListener.class, Thread.currentThread().getContextClassLoader());
//        // 获取订阅者信息
//        this.eventListenersMap = SubscriberRegistryUtils.getRegisterSubscriber(this, subscribers == null ? null : new ArrayList<>(subscribers));
        cache = Caffeine.newBuilder().maximumSize(1000L)
                .expireAfterWrite(1L, TimeUnit.MINUTES)
                .refreshAfterWrite(10L, TimeUnit.SECONDS)
                .build(event -> (Set<Class<?>>) TypeToken.of(event.getClass()).getTypes().rawTypes());
    }

    @Override
    public void publishEvent(Event event) {
        if (eventListenersMap.isEmpty()) {
            return;
        }
        // 订阅者
        List<SubscriberRegistryUtils.Subscriber> subscribers = new ArrayList<>();
        Set<Class<?>> classes = cache.get(event);
        if (!CollectionUtils.isEmpty(classes)) {
            for (Class<?> aClass : classes) {
                List<SubscriberRegistryUtils.Subscriber> list = eventListenersMap.get(aClass);
                if (list != null) {
                    subscribers.addAll(list);
                }
            }
        }
        for (SubscriberRegistryUtils.Subscriber subscriber : subscribers) {
            try {
                SubscriberRegistryUtils.MethodIdentifier methodIdentifier = subscriber.getMethodIdentifier();
                // 异步发布事件
                if (methodIdentifier.isAsync()) {
                    // 上下文
                    CommonRequestBO request = (CommonRequestBO) WebRequestContext.get(WebRequestContextEnum.COMMON_REQUEST);
                    executor.execute(() -> {
                        try {
                            WebRequestContext.set(WebRequestContextEnum.COMMON_REQUEST, request);
                            // 调用逻辑
                            methodIdentifier.getMethod().invoke(subscriber.getTarget(), event);
                        } catch (IllegalAccessException | InvocationTargetException e) {
                            log.info("Event bus error,e", e);
                        } finally {
                            WebRequestContext.set(WebRequestContextEnum.COMMON_REQUEST, null);
                        }
                    });
                } else {
                    // 发布事件通知
                    methodIdentifier.getMethod().invoke(subscriber.getTarget(), event);
                }

            } catch (IllegalAccessException | InvocationTargetException e) {
                throw new RuntimeException(e);
            }
        }
    }

    @Override
    public void setApplicationContext(ApplicationContext applicationContext) throws BeansException {
        Map<String, EventListener> listenerMap = applicationContext.getBeansOfType(EventListener.class);
        Collection<EventListener> subscribers = listenerMap.values();
        // 获取订阅者信息
        this.eventListenersMap.putAll(SubscriberRegistryUtils.getRegisterSubscriber(this, new ArrayList<>(subscribers)));
        // 线程池
        executor = new ThreadPoolExecutor(corePoolSize, maxPoolSize, 1, TimeUnit.MINUTES, new LinkedBlockingQueue<>(100), new ThreadPoolExecutor.CallerRunsPolicy());
    }
}
