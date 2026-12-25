package io.omnitracing.observation.ai.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;

import javax.servlet.Filter;
import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.ServletResponseWrapper;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * SSE 响应剥壳过滤器
 * 背景：OpenTelemetry Java Agent 的 servlet-3.0 instrumentation 会用
 * {@code ContentCacheResponseWrapper} 把 HttpServletResponse 包一层，
 * 将写入的字节全部缓存到内存中的 ByteArrayOutputStream，等请求结束才一次性 flush。
 * 这会导致 SSE 流式接口"堆积到最后才返回"，无法实现实时流式推送。
 *
 * 解决方案：在 Filter 层判断路径/Accept 后，把当前 response 中所有 ServletResponseWrapper
 * 剥离，拿到最底层的原始 HttpServletResponse，向下游传递。这样 Controller 拿到的是
 * 未被 OTel 缓存包装的响应，flush 时会直接写到 socket。
 *
 */
@Configuration
@Slf4j
public class SseUnwrapFilter {

    @Bean
    public FilterRegistrationBean<Filter> sseUnwrapFilterRegistration() {
        FilterRegistrationBean<Filter> reg = new FilterRegistrationBean<>();
        reg.setFilter(new Filter() {

            @Override
            public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
                    throws IOException, ServletException {
                if (!(request instanceof HttpServletRequest) || !(response instanceof HttpServletResponse)) {
                    chain.doFilter(request, response);
                    return;
                }
                HttpServletRequest req = (HttpServletRequest) request;
                HttpServletResponse resp = (HttpServletResponse) response;

                if (!needUnwrap(req)) {
                    chain.doFilter(request, response);
                    return;
                }

                HttpServletResponse rawResp = unwrap(resp);
                if (rawResp != resp)  {
                    // 关键：把原始 response 传下去，OTel 的 ContentCacheResponseWrapper 就被绕过了
                    chain.doFilter(request, rawResp);
                    return;
                }
                chain.doFilter(request, response);
            }
        });

        // 路径匹配：这里放宽到所有请求，内部再用 needUnwrap 判断，避免漏配
        reg.addUrlPatterns("/*");
        reg.setOrder(Ordered.LOWEST_PRECEDENCE);
        reg.setName("sseUnwrapFilter");
        return reg;
    }

    /**
     * 判断本次请求是否需要剥掉响应体缓存 wrapper
     * <p>
     * 判断规则（满足任一即命中）：
     * 1. Accept 头包含 text/event-stream
     * 2. 请求路径命中 SSE 前缀白名单
     */
    private boolean needUnwrap(HttpServletRequest req) {
        String accept = req.getHeader("Accept");
        if (accept != null && accept.contains("text/event-stream")) {
            return true;
        }
        String uri = req.getRequestURI();
        if (uri == null) {
            return false;
        }
        // 按需扩展 SSE 路径白名单
        return uri.contains("/ask")
                || uri.contains("/stream")
                || uri.contains("/sse");
    }

    /**
     * 递归剥掉所有 ServletResponseWrapper，返回最底层的 HttpServletResponse
     */
    private HttpServletResponse unwrap(HttpServletResponse response) {
        ServletResponse cur = response;
        while (cur instanceof ServletResponseWrapper) {
            ServletResponse inner = ((ServletResponseWrapper) cur).getResponse();
            if (inner == null || inner == cur) {
                break;
            }
            cur = inner;
        }
        return (cur instanceof HttpServletResponse) ? (HttpServletResponse) cur : response;
    }
}
