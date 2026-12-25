package io.omnitracing.alerthub.config.interceptor;

import com.alibaba.fastjson.JSON;
import io.omnitracing.alerthub.config.ApolloApplicationConfig;
import io.omnitracing.alerthub.exception.ErrorCode;
import io.omnitracing.alerthub.model.BaseResponse;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.MapUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.util.Enumeration;
import java.util.Map;

/**
 * @create 2025/1/7 10:51
 * @description 临时-安全防护拦截器
 */
@Slf4j
@Component
public class SecurityInterceptor implements HandlerInterceptor {

    @Autowired
    private ApolloApplicationConfig applicationConfig;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String requestUri = request.getRequestURI();
        if (!applicationConfig.getSecurityUrls().contains(requestUri)) {
            return true;
        }
        return securityCheck(request, response);
    }

    /**
     * 指定header匹配正则规则，则进行拦截
     *
     * @param request
     * @param response
     */
    private boolean securityCheck(HttpServletRequest request, HttpServletResponse response) {
        printHeaderIfNecessary(request);
        Map<String, String> securityHeaderMap = applicationConfig.getSecurityHeaderMap();
        if (MapUtils.isEmpty(securityHeaderMap)) {
            return true;
        }
        try {
            for (String specialHeader : securityHeaderMap.keySet()) {
                String matchRegex = securityHeaderMap.get(specialHeader);
                Enumeration<String> requestHeaders = request.getHeaders(specialHeader);
                while (requestHeaders.hasMoreElements()) {
                    String requestHeaderValue = requestHeaders.nextElement();
                    if (!requestHeaderValue.matches(matchRegex)) {
                        continue;
                    }
                    //匹配命中规则，则拦截
                    log.warn("match request header:{},rule:{} is invalid", requestHeaderValue, matchRegex);
                    BaseResponse<String> errorResponse = new BaseResponse<>();
                    errorResponse.setCode(ErrorCode.UNKNOWN_ERROR.getCode());
                    errorResponse.setMessage(ErrorCode.UNKNOWN_ERROR.formatMessage("invalid request"));
                    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                    response.getWriter().write(JSON.toJSONString(errorResponse));
                    return false;
                }
            }
        } catch (Exception e) {
            log.error("securityCheck error:",e);
        }
        return true;
    }

    /**
     * 方便上线后配置拦截规则进行调试使用
     *
     * @param request
     */
    private void printHeaderIfNecessary(HttpServletRequest request) {
        if (applicationConfig.getPrintHeaderSwitch()) {
            Enumeration<String> enumeration = request.getHeaderNames();
            while (enumeration.hasMoreElements()) {
                String headerName = enumeration.nextElement();
                String lower = headerName.toLowerCase();
                if (lower.contains("auth") || lower.contains("cookie") || lower.contains("token")) {
                    log.info("{}:<redacted>", headerName);
                } else {
                    log.info("{}:{}", headerName, request.getHeader(headerName));
                }
            }
        }
    }

}
