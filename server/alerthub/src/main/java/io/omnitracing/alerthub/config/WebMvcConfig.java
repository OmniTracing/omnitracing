package io.omnitracing.alerthub.config;

import io.omnitracing.alerthub.config.interceptor.OpenApiTokenInterceptor;
import io.omnitracing.alerthub.config.interceptor.SecurityInterceptor;
import io.omnitracing.alerthub.config.interceptor.IdentityHeaderInterceptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebMvcConfig implements WebMvcConfigurer {


    @Autowired
    private IdentityHeaderInterceptor identityHeaderInterceptor;
    @Autowired
    private SecurityInterceptor securityInterceptor;
    @Autowired
    private OpenApiTokenInterceptor openApiTokenInterceptor;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(securityInterceptor);
        registry.addInterceptor(identityHeaderInterceptor);
        registry.addInterceptor(openApiTokenInterceptor).addPathPatterns("/openapi/**");
    }
}
