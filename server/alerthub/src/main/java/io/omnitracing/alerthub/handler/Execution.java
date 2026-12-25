package io.omnitracing.alerthub.handler;

import io.omnitracing.alerthub.async.event.AlertEvent;
import io.omnitracing.alerthub.handler.context.ExchangeContext;
import io.omnitracing.alerthub.handler.context.ExchangeContextFactory;
import io.omnitracing.alerthub.handler.filter.Filter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeansException;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static com.google.common.base.Preconditions.checkNotNull;

/**
 * 告警事件处理流程主入口
 */
@Component
public class Execution implements ApplicationContextAware {

    private static final Logger log = LoggerFactory.getLogger(Execution.class);

    private List<AlertHandler> handlers = new ArrayList<>();

    private AlertHandler rootHandler;

    private final ExchangeContextFactory contextFactory;

    public Execution(ExchangeContextFactory exchangeContextFactory) {
        this.contextFactory = exchangeContextFactory;
    }


    private ApplicationContext applicationContext;
    @Override
    public void setApplicationContext(ApplicationContext applicationContext) throws BeansException {
        this.applicationContext = applicationContext;
    }

    @PostConstruct
    public void init() {
        // Handlers are resolved from the Spring container, not from java.util.ServiceLoader.
        //
        // The internal original also ran an SPI lookup here and then immediately discarded
        // the result in favour of the Spring beans (the code carried a comment saying as
        // much). That made the SPI lookup dead code that still required a proprietary
        // registry class, so it was removed rather than reimplemented. The SPI registration
        // files under META-INF/services are likewise unused by this path; they are kept only
        // because the original main() below reads them for debugging.
        Map<String, AlertHandler> handlerBeans = applicationContext.getBeansOfType(AlertHandler.class);
        Collection<AlertHandler> providers = new ArrayList<>(handlerBeans.values());

        // desc order
        handlers = providers.stream().sorted((h1, h2) -> {
            int o1 = h1.getClass().getAnnotation(Order.class).value();
            int o2 = h2.getClass().getAnnotation(Order.class).value();
            return o2 - o1;
        }).collect(Collectors.toList());

        if (handlers.isEmpty()) {
            throw new IllegalStateException("No alert handler found");
        }
        this.rootHandler = this.buildHandlerChain(handlers);
    }

    /**
     * 执行根处理器
     */
    public ExchangeContext executeRootHandler(AlertEvent event) throws Exception {
        checkNotNull(event, "event must not be null");
        // TODO custom labels query from biz_group settings

        // prepare exchange
        ExchangeContext exchange = contextFactory.createExchangeContext(event, null);

        rootHandler.handle(exchange);
        return exchange;
    }

    private AlertHandler buildHandlerChain(List<AlertHandler> handlers) {
        AlertHandler root = null;
        for (AlertHandler handler : handlers) {
            handler.setNext(root);
            root = handler;
        }
        return root;
    }

    /**
     * Debugging aid: lists the SPI-registered handlers and filters.
     *
     * <p>Kept because it is a useful diagnostic for a fork-and-extend deployment, now reading
     * {@code META-INF/services} through the JDK {@link java.util.ServiceLoader} instead of a
     * proprietary registry. Note this is debug-only: the actual handler chain is built from
     * Spring beans in {@link #init()}.
     */
    public static void main(String[] args) {
        ClassLoader cl = Thread.currentThread().getContextClassLoader();
        System.out.println("-- AlertHandler SPI --");
        for (AlertHandler handler : java.util.ServiceLoader.load(AlertHandler.class, cl)) {
            System.out.println(handler.getClass().getAnnotation(Order.class).value() + ": " + handler.getClass().getName());
        }
        System.out.println("-- Filter SPI --");
        for (Filter filter : java.util.ServiceLoader.load(Filter.class, cl)) {
            System.out.println(filter.getClass().getAnnotation(Order.class).value() + ": " + filter.getClass().getName());
        }
    }

}
