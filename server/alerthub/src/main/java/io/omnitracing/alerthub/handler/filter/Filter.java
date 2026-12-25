package io.omnitracing.alerthub.handler.filter;

import io.omnitracing.alerthub.handler.context.ExchangeContext;

/**
 * 各种聚合降噪处理
 */
public interface Filter {

    void doFilter(ExchangeContext exchange, FilterChain chain) throws Exception;

}
