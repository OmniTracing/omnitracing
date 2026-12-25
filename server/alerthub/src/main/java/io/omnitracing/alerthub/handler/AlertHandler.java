package io.omnitracing.alerthub.handler;

import io.omnitracing.alerthub.handler.context.ExchangeContext;

/**
 * 告警事件处理器, 抑制 > 分派 > 通知
 */
public interface AlertHandler {

    void handle(ExchangeContext exchange) throws Exception;

    void setNext(AlertHandler next);

}
