/*
 * Copyright 2026 The OmniTracing Authors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.omnitracing.alerthub.config.interceptor;

import io.omnitracing.alerthub.common.bo.req.CommonRequestBO;
import io.omnitracing.alerthub.common.enums.WebRequestContextEnum;
import io.omnitracing.alerthub.config.ApolloApplicationConfig;
import io.omnitracing.alerthub.web.controller.req.UserInfoVO;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.math.NumberUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.util.UUID;

/**
 * Establishes the request identity for downstream code.
 *
 * <p>Replaces the legacy proprietary gateway JWE interceptor. Per
 * ADR-0003 the console issues a standard JWT, the gateway validates it and forwards the
 * caller's identity as plain headers; this service never holds a decryption key.
 *
 * <p>The two headers must only be writable by the gateway. Strip client-supplied values of
 * the same names at the Ingress, otherwise identity is forgeable.
 *
 * <p>What is preserved from the original: the request context is always populated (so
 * {@code UserUtil}/{@code TraceInfoConverter} never NPE), a trace id is always generated, the
 * project id header is honoured, and the URL whitelist still short-circuits before any
 * identity work. What changed: a request without identity now proceeds as anonymous instead
 * of being rejected — the original returned {@code false} whenever the JWE was missing,
 * expired, or undecryptable, which in an open deployment would reject every request.
 */
@Configuration
@Slf4j
public class IdentityHeaderInterceptor implements HandlerInterceptor {

    @Value("${auth.identity.user-header:X-User-Name}")
    private String userHeader;

    @Value("${auth.identity.display-name-header:X-User-Display-Name}")
    private String displayNameHeader;

    @Autowired
    private ApolloApplicationConfig apolloApplicationConfig;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        CommonRequestBO commonRequestBO = new CommonRequestBO();
        commonRequestBO.setTraceId(UUID.randomUUID().toString());

        if (isUrlWhiteList(request.getRequestURI())) {
            WebRequestContext.set(WebRequestContextEnum.COMMON_REQUEST, commonRequestBO);
            return true;
        }

        String loginName = request.getHeader(userHeader);
        if (StringUtils.isNotBlank(loginName)) {
            UserInfoVO userInfoVO = new UserInfoVO();
            userInfoVO.setLoginName(loginName.trim());
            String displayName = request.getHeader(displayNameHeader);
            if (StringUtils.isNotBlank(displayName)) {
                userInfoVO.setChineseName(displayName);
            }
            applyProjectIdHeader(request, userInfoVO);
            commonRequestBO.setUserInfoVO(userInfoVO);
        }

        WebRequestContext.set(WebRequestContextEnum.COMMON_REQUEST, commonRequestBO);
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        // afterCompletion rather than postHandle: the latter does not run when the handler
        // throws, which would leak the ThreadLocal into the next pooled request.
        WebRequestContext.clear();
    }

    private void applyProjectIdHeader(HttpServletRequest request, UserInfoVO userInfoVO) {
        String projectId = request.getHeader(resolveProjectIdHeader());
        if (StringUtils.isNotBlank(projectId) && NumberUtils.isCreatable(projectId)) {
            userInfoVO.setProjectId(Integer.valueOf(projectId.trim()));
        }
    }

    /** Kept configurable so existing deployments do not have to rename the header. */
    private String resolveProjectIdHeader() {
        String configured = apolloApplicationConfig.getProjectIdHeader();
        return StringUtils.isBlank(configured) ? "X-Project-Id" : configured;
    }

    private boolean isUrlWhiteList(String url) {
        try {
            for (String item : apolloApplicationConfig.getUrlWhiteList().split(",")) {
                if (item.trim().equals(url)) {
                    return true;
                }
            }
        } catch (Exception e) {
            // An unset or malformed whitelist must not break every request.
            log.error("url whitelist config error", e);
        }
        return false;
    }
}
