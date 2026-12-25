package io.omnitracing.alerthub.handler;

import io.omnitracing.alerthub.Constants;
import io.omnitracing.alerthub.async.event.AlertEvent;
import io.omnitracing.alerthub.handler.context.ExchangeContext;
import io.omnitracing.alerthub.handler.filter.Filter;
import io.omnitracing.alerthub.handler.filter.FilterChain;
import org.redisson.api.LockOptions;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import javax.annotation.Resource;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import static com.google.common.base.Preconditions.checkNotNull;

/**
 * 告警抑制处理器
 */
@Order(Constants.FILTER_CHAIN_HANDLER_ORDER)
@Component
public class FilterHandler extends AbstractAlertHandler {

    private static final Logger log = LoggerFactory.getLogger(FilterHandler.class);

    @Resource
    private RedissonClient redisson;

    private final List<Filter> filters;

    public FilterHandler() {
        this(null, null);
    }

    public FilterHandler(AlertHandler next, List<Filter> filters) {
        super(next);
        this.filters = initFilterList();
    }

    @PostConstruct
    private void init() {}

    private static List<Filter> initFilterList() {
        // Filters are discovered through java.util.ServiceLoader, reading the standard
        // META-INF/services files. This replaces a proprietary registry class that did the
        // same lookup; unlike the handler chain (which uses Spring beans), the filter chain
        // genuinely relies on SPI, so the lookup is kept rather than removed.
        ClassLoader cl = Thread.currentThread().getContextClassLoader();
        List<Filter> filters = new ArrayList<>();
        for (Filter filter : java.util.ServiceLoader.load(Filter.class, cl)) {
            filters.add(filter);
        }
        return filters.stream().sorted((h1, h2) -> {
            int order1 = h1.getClass().getAnnotation(Order.class).value();
            int order2 = h2.getClass().getAnnotation(Order.class).value();
            return order1 - order2;
        }).collect(Collectors.toList());
    }

    @Override
    public void handle(ExchangeContext exchange) throws Exception {
        checkNotNull(exchange, "context must not be null");

        if (filters != null && !filters.isEmpty()) {
            AlertEvent event = exchange.getEvent();
            RLock lock = redisson.getSpinLock("alerthub:lock:alert_event_" + event.getHash(), LockOptions.defaults());
            // 避免锁超过 1s，unlock() 在 finally 中抛异常会直接中断 handle()
            lock.lock(5, TimeUnit.SECONDS);
            try {
                FilterChain chain = new FilterChainImpl(filters);
                chain.doFilter(exchange, false);
            } finally {
                this.unlockQuietly(lock);
            }
        }
        if (hasNext()) {
            next.handle(exchange);
        }
    }

    /**
     * 释放锁，锁已过期或已被其他线程持有时只记录日志，不抛异常
     * 避免 finally 抛异常中断 Filter -> Dispatch -> Notify 的 handler 链路
     *
     * @param lock
     */
    private void unlockQuietly(RLock lock) {
        try {
            if (!lock.isHeldByCurrentThread()) {
                log.warn("Alert event lock is not held by current thread, skip unlock, lock={}", lock.getName());
                return;
            }
            lock.unlock();
        } catch (Exception e) {
            log.warn("Unlock alert event lock failed, lock={}", lock.getName(), e);
        }
    }

    private static class FilterChainImpl implements FilterChain {

        int index = 0;
        private final List<Filter> filters;

        private FilterChainImpl(List<Filter> filters) {
            this.filters = filters;
        }

        @Override
        public void doFilter(ExchangeContext exchange, boolean filtered) {
            try {
                if (filtered) {
                    String filterName = filters.get(index - 1).getClass().getName();
                    log.info("Filtered exchange by {}, {}", filterName, exchange);

                    exchange.turnOffNotify();
                    return;
                }

                int i = index++;
                if (i < filters.size()) {
                    // Calculate execution time
                    long startTime = System.currentTimeMillis();
                    filters.get(i).doFilter(exchange, this);

                    long endTime = System.currentTimeMillis();
                    long costTime = endTime - startTime;
                    if (costTime > 100) { // log if execution time > 50ms
                        log.info("Filter[{}] execution cost: {} ms for incident: {}",
                                filters.get(i).getClass().getName(), costTime, exchange.getIncident().getIncidentId());
                    }
                }
            } catch (Exception e) {
                throw new HandleException(e);
            } finally {
                index--;
            }
        }

    }


}
