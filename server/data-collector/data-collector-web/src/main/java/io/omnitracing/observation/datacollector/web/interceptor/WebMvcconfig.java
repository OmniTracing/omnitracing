package io.omnitracing.observation.datacollector.web.interceptor;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.List;

/**
 * @create 2024/11/29 15:48
 */
@EnableWebMvc
@Configuration
public class WebMvcconfig implements WebMvcConfigurer {

    @Autowired
    private LoginInterceptor loginInterceptor;

    /**
     * 登录拦截器排除路径，从apollo配置读取，逗号分隔
     */
    @Value("#{'${login.interceptor.exclude.paths:/health/**,/actuator/**,/topology/**,/paas/instance/saveOrUpdate,/internal/**}'.split(',')}")
    private List<String> excludePathPatterns;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(loginInterceptor).order(1).excludePathPatterns(excludePathPatterns)
                .addPathPatterns("/**");
    }

}
