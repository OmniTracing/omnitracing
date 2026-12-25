package io.omnitracing.observation.datacollector.web.interceptor;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.util.HashMap;
import java.util.Map;

/**
 * 访问鉴权拦截器（支持可选启用与 Token 验证）
 */
@Slf4j
@Component
public class LoginInterceptor implements HandlerInterceptor {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    @Value("${omni.collector.auth.enabled:false}")
    private boolean authEnabled;

    @Value("${omni.collector.auth.header:X-Omni-Auth}")
    private String authHeaderName;

    @Value("${omni.collector.auth.token:}")
    private String expectedToken;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        if (!authEnabled) {
            return true;
        }
        String header = request.getHeader(authHeaderName);
        boolean authenticated = StringUtils.isNotBlank(expectedToken) && expectedToken.equals(header);

        if (!authenticated) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setCharacterEncoding("UTF-8");
            Map<String, Object> body = new HashMap<>(3);
            body.put("code", HttpServletResponse.SC_FORBIDDEN);
            body.put("message", "无访问权限");
            body.put("data", null);
            response.getWriter().write(OBJECT_MAPPER.writeValueAsString(body));
            return false;
        }
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) throws Exception {
    }
}
