package io.omnitracing.observation.core.config;

import io.omnitracing.observation.core.remote.PrometheusFeignService;
import io.omnitracing.observation.core.remote.response.PrometheusResponse;
import io.omnitracing.observation.core.utils.feign.OpenFeignOptions;
import io.omnitracing.observation.core.utils.feign.OpenFeignUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * @create 2025/10/17 15:25
 * @description 远程调用服务配置
 */
@Configuration
@Slf4j
public class RemoteServiceConfig {

    @Autowired
    private ApplicationConfig applicationConfig;

    @Bean
    public PrometheusFeignService prometheusFeignService(){
        // todo 要考虑是否添加连接池
        OpenFeignOptions options = new OpenFeignOptions();
        return OpenFeignUtils.createRemoteService(PrometheusFeignService.class, options, applicationConfig.getPrometheusHost(), PrometheusResponse.class);
    }
}
