package io.omnitracing.observation.ai.config;

import io.omnitracing.observation.ai.utils.LoginUtils;
import io.omnitracing.observation.ai.vo.resp.UserInfo;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;

/**
 * 从可信网关注入的请求头读取当前用户，写入 {@link LoginUtils}。
 *
 * <p>开源版的身份由 ui-console 签发 JWT，
 * 在网关/Ingress 层完成校验后以明文头透传给下游服务（ADR-0003）。本服务只读头，
 * 不再持有任何解密密钥。</p>
 *
 * <p>安全前提：这两个头只能由网关写入。部署时须在 Ingress 上剥离客户端自带的同名头，
 * 否则调用方可伪造身份。</p>
 *
 * <p>对下游的契约保持不变：仍通过 {@link LoginUtils#getStaffName()} /
 * {@link LoginUtils#getStaffNameCn()} 读取，调用方无需改动。</p>
 */
@Configuration
public class IdentityHeaderInterceptor implements HandlerInterceptor {

    @Value("${auth.identity.user-header:X-User-Name}")
    private String userHeader;

    @Value("${auth.identity.display-name-header:X-User-Display-Name}")
    private String displayNameHeader;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String loginName = request.getHeader(userHeader);
        if (!StringUtils.hasText(loginName)) {
            return true;
        }
        UserInfo userInfo = new UserInfo();
        userInfo.setLoginName(loginName.trim());
        String displayName = request.getHeader(displayNameHeader);
        if (StringUtils.hasText(displayName)) {
            // 显示名可能含中文，网关按 RFC 3986 编码传递。
            // 注意本模块 target=Java 8，不能用 Java 10+ 的 URLDecoder.decode(String, Charset)。
            try {
                userInfo.setChineseName(URLDecoder.decode(displayName, StandardCharsets.UTF_8.name()));
            } catch (java.io.UnsupportedEncodingException e) {
                userInfo.setChineseName(displayName);
            }
        }
        LoginUtils.setLoginUser(userInfo);
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        // 用 afterCompletion 而非 postHandle：后者在异常路径上不执行，会导致 ThreadLocal 泄漏到线程池中的下一个请求
        LoginUtils.clear();
    }
}
