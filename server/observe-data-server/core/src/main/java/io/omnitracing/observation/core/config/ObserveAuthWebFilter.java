package io.omnitracing.observation.core.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * Optional token authentication WebFilter (disabled by default via observe.auth.enabled=false).
 */
@Component
@ConditionalOnProperty(name = "observe.auth.enabled", havingValue = "true")
public class ObserveAuthWebFilter implements WebFilter {

    private static final String BEARER_PREFIX = "Bearer ";

    @Value("${observe.auth.token:}")
    private String expectedToken;

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        String path = exchange.getRequest().getPath().value();
        if ("/v1/api_server/health".equals(path) || path.startsWith("/actuator/health")) {
            return chain.filter(exchange);
        }
        String supplied = extractToken(exchange.getRequest().getHeaders());
        if (StringUtils.hasText(expectedToken) && constantTimeEquals(expectedToken, supplied)) {
            return chain.filter(exchange);
        }
        exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
        return exchange.getResponse().setComplete();
    }

    private static String extractToken(HttpHeaders headers) {
        String apiKey = headers.getFirst("X-API-Key");
        if (StringUtils.hasText(apiKey)) {
            return apiKey.trim();
        }
        String auth = headers.getFirst(HttpHeaders.AUTHORIZATION);
        if (StringUtils.hasText(auth) && auth.startsWith(BEARER_PREFIX)) {
            return auth.substring(BEARER_PREFIX.length()).trim();
        }
        return "";
    }

    private static boolean constantTimeEquals(String a, String b) {
        if (a == null || b == null) {
            return false;
        }
        return MessageDigest.isEqual(
                a.getBytes(StandardCharsets.UTF_8),
                b.getBytes(StandardCharsets.UTF_8));
    }
}
