package io.omnitracing.alerthub.async;

import io.omnitracing.alerthub.async.event.Event;

public interface EventBus {

    // 发布事件
    void publishEvent(Event event);

//    /**
//     * 注册订阅
//     *
//     * @param eventSubscriber
//     */
//    void register(EventSubscriber eventSubscriber);
//
//    /**
//     * 取消订阅
//     *
//     * @param eventSubscriber
//     */
//    void unregister(EventSubscriber eventSubscriber);

}
