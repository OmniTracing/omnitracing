package io.omnitracing.observation.core.web.filter;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;

/**
 * 请求线程分派过滤器：把可能同步阻塞的接口从 event-loop 切到 {@code apiWorkerScheduler}，
 * 避免 高峰期 慢请求占满 event-loop 拖垮 其他接口
 *
 * <p>白名单（保留在 event-loop）：health 接口、完全响应式的 log 接口。
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestDispatcherWebFilter implements WebFilter {

    private static final String HEALTH_PATH = "/v1/api_server/health";
    private static final String LOG_PATH_PREFIX = "/v1/api_server/log/";

    private final Scheduler apiWorkerScheduler;

    public RequestDispatcherWebFilter(@Qualifier("apiWorkerScheduler") Scheduler apiWorkerScheduler) {
        this.apiWorkerScheduler = apiWorkerScheduler;
    }

    @Override
    @NonNull
    public Mono<Void> filter(@NonNull ServerWebExchange exchange, @NonNull WebFilterChain chain) {
        String path = exchange.getRequest().getURI().getPath();
        if (shouldStayOnEventLoop(path)) {
            return chain.filter(exchange);
        }
        return chain.filter(exchange).subscribeOn(apiWorkerScheduler);
    }

    private boolean shouldStayOnEventLoop(String path) {
        if (path == null) {
            return false;
        }
        return HEALTH_PATH.equals(path) || path.startsWith(LOG_PATH_PREFIX);
    }
}
