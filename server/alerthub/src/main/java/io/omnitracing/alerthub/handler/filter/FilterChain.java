package io.omnitracing.alerthub.handler.filter;

import io.omnitracing.alerthub.handler.context.ExchangeContext;

public interface FilterChain {

    void doFilter(ExchangeContext exchange, boolean filtered);

}
