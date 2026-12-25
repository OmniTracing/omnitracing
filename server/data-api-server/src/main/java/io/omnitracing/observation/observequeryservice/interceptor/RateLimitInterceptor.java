package io.omnitracing.observation.observequeryservice.interceptor;

import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import com.google.common.util.concurrent.RateLimiter;
import io.omnitracing.observation.observequeryservice.config.RateLimitProperties;
import io.omnitracing.observation.observequeryservice.model.ApiResponse;
import io.omnitracing.observation.observequeryservice.model.UserContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.HandlerInterceptor;
import tools.jackson.databind.ObjectMapper;

import java.util.concurrent.TimeUnit;

@Slf4j
@Component
@SuppressWarnings("UnstableApiUsage")
public class RateLimitInterceptor implements HandlerInterceptor {

    private final RateLimitProperties rateLimitProperties;
    private final ObjectMapper objectMapper;
    private final ConfigurableEnvironment environment;

    private static final String KEY_PREFIX_USER = "user:";
    private static final String KEY_PREFIX_CALLER = "caller:";

    private final Cache<String, RateLimiter> rateLimiters;

    public RateLimitInterceptor(RateLimitProperties rateLimitProperties, ObjectMapper objectMapper, ConfigurableEnvironment environment) {
        this.rateLimitProperties = rateLimitProperties;
        this.objectMapper = objectMapper;
        this.rateLimiters = CacheBuilder.newBuilder()
                .maximumSize(10000)
                .expireAfterAccess(10, TimeUnit.MINUTES)
                .build();
        this.environment = environment;
    }

    @Override
    public boolean preHandle(@NonNull HttpServletRequest request, @NonNull HttpServletResponse response, @NonNull Object handler) throws Exception {
        if (!rateLimitProperties.isEnabled()) {
            return true;
        }

        UserContext userContext = UserContext.getCurrentUser();
        if (userContext == null) {
            return true;
        }

        String rateLimitKey;
        double qps;
        String userName = userContext.getUserName();
        String caller = userContext.getCaller();

        if (StringUtils.hasText(userName)) {
            rateLimitKey = KEY_PREFIX_USER + userName;
            Double userQps = rateLimitProperties.getUserQps(userName);
            qps = (userQps != null) ? userQps : rateLimitProperties.getCallerQps(caller);
        } else {
            rateLimitKey = KEY_PREFIX_CALLER + caller;
            qps = rateLimitProperties.getCallerQps(caller);
        }

        final double targetQps = qps;
        RateLimiter rateLimiter = rateLimiters.get(rateLimitKey, () -> RateLimiter.create(targetQps));
        if (Double.compare(rateLimiter.getRate(), targetQps) != 0) {
            rateLimiter.setRate(targetQps);
        }

        if (!rateLimiter.tryAcquire()) {
            log.warn("限流: key={}, qps={}, uri={}", rateLimitKey, qps, request.getRequestURI());
            writeTooManyRequestsResponse(response);
            return false;
        }

        return true;
    }

    private void writeTooManyRequestsResponse(HttpServletResponse response) throws Exception {
        response.setStatus(429);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write(objectMapper.writeValueAsString(ApiResponse.error(429, "请求过于频繁，请稍后再试")));
    }

    /**
     * Rebind rate limit settings from the Spring environment (Apollo removed).
     */
    public void refresh() {
        Binder.get(environment).bind("app.rate-limit", Bindable.ofInstance(rateLimitProperties));
    }
}
