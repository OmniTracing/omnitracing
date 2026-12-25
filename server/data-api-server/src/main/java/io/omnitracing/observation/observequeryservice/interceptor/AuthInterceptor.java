package io.omnitracing.observation.observequeryservice.interceptor;

import io.omnitracing.observation.observequeryservice.config.ApiKeyProperties;
import io.omnitracing.observation.observequeryservice.config.ApiKeyProperties.ApiKeyConfig;
import io.omnitracing.observation.observequeryservice.model.ApiResponse;
import io.omnitracing.observation.observequeryservice.model.UserContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.HandlerInterceptor;
import tools.jackson.databind.ObjectMapper;

@Slf4j
@Component
@RequiredArgsConstructor
public class AuthInterceptor implements HandlerInterceptor {

    public static final String HEADER_API_KEY = "X-API-Key";
    public static final String HEADER_USER_NAME = "X-User-Name";

    private final ApiKeyProperties apiKeyProperties;
    private final ObjectMapper objectMapper;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        String apiKey = request.getHeader(HEADER_API_KEY);

        if (!StringUtils.hasText(apiKey)) {
            log.warn("鉴权失败: 缺少API Key, uri={}", request.getRequestURI());
            writeUnauthorizedResponse(response, "缺少API Key");
            return false;
        }

        ApiKeyConfig keyConfig = apiKeyProperties.findByApiKey(apiKey);
        if (keyConfig == null) {
            log.warn("鉴权失败: 无效API Key, uri={}", request.getRequestURI());
            writeUnauthorizedResponse(response, "无效的API Key");
            return false;
        }

        String userName = request.getHeader(HEADER_USER_NAME);

        if (keyConfig.isRequireUserName() && !StringUtils.hasText(userName)) {
            log.warn("鉴权失败: 缺少用户名, caller={}, uri={}", keyConfig.getCaller(), request.getRequestURI());
            writeUnauthorizedResponse(response, "该API Key要求提供X-User-Name");
            return false;
        }

        UserContext.setCurrentUser(UserContext.builder()
                .caller(keyConfig.getCaller())
                .userName(userName)
                .build());

        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        UserContext.clear();
    }

    private void writeUnauthorizedResponse(HttpServletResponse response, String message) throws Exception {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write(objectMapper.writeValueAsString(ApiResponse.unauthorized(message)));
    }
}
