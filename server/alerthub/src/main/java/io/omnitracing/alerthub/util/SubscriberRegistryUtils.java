package io.omnitracing.alerthub.util;

import com.google.common.base.Objects;
import com.google.common.reflect.TypeToken;
import io.omnitracing.alerthub.anno.EventBusListenerAnno;
import io.omnitracing.alerthub.async.EventBus;
import io.omnitracing.alerthub.async.EventListener;
import lombok.Data;
import lombok.experimental.Accessors;

import javax.annotation.CheckForNull;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;


/**
 * @create 2023/12/25 14:45
 */
public class SubscriberRegistryUtils {

    /**
     * 获取注册事件的方法
     *
     * @param eventBus
     * @param subscribers
     * @return
     */
    public static Map<Class<?>, List<SubscriberRegistryUtils.Subscriber>> getRegisterSubscriber(EventBus eventBus, List<EventListener> subscribers) {
        Map<Class<?>, List<SubscriberRegistryUtils.Subscriber>> eventListenersMap = new HashMap<>();
        if (subscribers == null) {
            return eventListenersMap;
        }
        // 获取订阅者信息
        for (EventListener subscriber : subscribers) {
            List<SubscriberRegistryUtils.MethodIdentifier> list = SubscriberRegistryUtils.getAnnotatedMethods(subscriber.getClass());
            for (SubscriberRegistryUtils.MethodIdentifier methodIdentifier : list) {
                Class<?> eventType = methodIdentifier.getMethod().getParameterTypes()[0];
                List<SubscriberRegistryUtils.Subscriber> listeners = eventListenersMap.computeIfAbsent(eventType, k -> new ArrayList<>());
                listeners.add(new SubscriberRegistryUtils.Subscriber(eventBus, subscriber, methodIdentifier));
            }
        }
        // 根据配置的排定顺序
        for (Map.Entry<Class<?>, List<SubscriberRegistryUtils.Subscriber>> entry : eventListenersMap.entrySet()) {
            List<SubscriberRegistryUtils.Subscriber> list = entry.getValue();
            if (list == null) {
                continue;
            }
            list.sort((h1, h2) -> {
                int order1 = h1.getMethodIdentifier().getOrder();
                int order2 = h2.getMethodIdentifier().getOrder();
                return order1 - order2;
            });
        }
        return eventListenersMap;
    }

    /**
     * 获取方法上面的注解
     * @param clazz
     * @return
     */
    public static List<MethodIdentifier> getAnnotatedMethods(Class<?> clazz) {
        Set<? extends Class<?>> supertypes = TypeToken.of(clazz).getTypes().rawTypes();
        List<MethodIdentifier> list = new ArrayList<>();
        for (Class<?> supertype : supertypes) {
            for (Method method : supertype.getDeclaredMethods()) {
                if (method.isAnnotationPresent(EventBusListenerAnno.class) && !method.isSynthetic()) {
                    EventBusListenerAnno annotation = method.getAnnotation(EventBusListenerAnno.class);
                    int order = annotation.order();
                    MethodIdentifier ident = new MethodIdentifier(method, order);
                    ident.setAsync(annotation.async());
                    list.add(ident);
                }
            }
        }
        return list;
    }


    @Data
    public static final class MethodIdentifier {

        /**
         * 方法
         */
        private final Method method;

        /**
         * 方法名
         */
        private final String name;

        /**
         * 参数列表
         */
        private final List<Class<?>> parameterTypes;

        /**
         * 排序
         */
        private Integer order;

        /**
         * 异步触发
         *
         * @return
         */
        private boolean async;

        MethodIdentifier(Method method, Integer order) {
            this.method = method;
            this.name = method.getName();
            this.parameterTypes = Arrays.asList(method.getParameterTypes());
            this.order = order;
        }

        @Override
        public int hashCode() {
            return Objects.hashCode(name, parameterTypes);
        }

        @Override
        public boolean equals(@CheckForNull Object o) {
            if (o instanceof MethodIdentifier) {
                MethodIdentifier ident = (MethodIdentifier) o;
                return name.equals(ident.name) && parameterTypes.equals(ident.parameterTypes);
            }
            return false;
        }
    }

    @Data
    @Accessors(chain = true)
    public static class Subscriber {

        /**
         * 属于哪个事件总线
         */
        final EventBus eventBus;

        /**
         * 调用方法的类
         */
        final Object target;

        /**
         * 注解定义
         */
        final MethodIdentifier methodIdentifier;

        public Subscriber(EventBus eventBus, Object target, MethodIdentifier methodIdentifier) {
            this.eventBus = eventBus;
            this.target = target;
            this.methodIdentifier = methodIdentifier;
            methodIdentifier.getMethod().setAccessible(true);
        }
    }

}
