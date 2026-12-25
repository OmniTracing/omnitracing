package io.omnitracing.alerthub.config.interceptor;

import com.alibaba.fastjson.JSON;
import io.omnitracing.alerthub.config.ApolloApplicationConfig;
import io.omnitracing.alerthub.exception.ErrorCode;
import io.omnitracing.alerthub.model.BaseResponse;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * @description openapi接口 token 认证拦截器
 *  仅对 /openapi/** 路径生效，从 header "X-Access-Token" 获取 token，
 *  与 apollo 配置中的 openapi.token 比对，校验通过才放行。
 */
@Slf4j
@Component
public class OpenApiTokenInterceptor implements HandlerInterceptor {

    /**
     * openapi token请求头名称
     */
    public static final String OPEN_API_TOKEN_HEADER = "X-Access-Token";

    @Autowired
    private ApolloApplicationConfig applicationConfig;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        String configToken = applicationConfig.getOpenapiToken();
        if (StringUtils.isBlank(configToken)) {
            log.warn("openapi token not configured, reject request: {}", request.getRequestURI());
            writeUnauthorizedResponse(response, "openapi token not configured");
            return false;
        }
        String token = request.getHeader(OPEN_API_TOKEN_HEADER);
        if (StringUtils.isBlank(token) || !configToken.equals(token)) {
            log.warn("invalid openapi token, uri:{}", request.getRequestURI());
            writeUnauthorizedResponse(response, "invalid openapi token");
            return false;
        }
        return true;
    }

    private void writeUnauthorizedResponse(HttpServletResponse response, String message) throws Exception {
        BaseResponse<String> errorResponse = new BaseResponse<>();
        errorResponse.setCode(ErrorCode.INVALID_USER.getCode());
        errorResponse.setMessage(ErrorCode.INVALID_USER.formatMessage() + ": " + message);
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write(JSON.toJSONString(errorResponse));
    }
}
