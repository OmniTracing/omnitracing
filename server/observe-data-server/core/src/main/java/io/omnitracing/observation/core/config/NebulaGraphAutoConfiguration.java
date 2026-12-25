package io.omnitracing.observation.core.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;

import java.net.UnknownHostException;

/**
 * @date 2026/8/10
 * @description nebula graph 自动装配
 */
@Configuration
@Slf4j
public class NebulaGraphAutoConfiguration {

    @Value("${omnitracing.observation.nebula.enabled:true}")
    private boolean nebulaEnabled;

    @Bean
    @ConditionalOnBean(NebulaGraphConfig.class)
    public NebulaGraphClient nebulaGraphClient(NebulaGraphConfig nebulaGraphConfig) throws UnknownHostException {
        NebulaGraphClient nebulaGraphClient = NebulaGraphClient.builder()
                .nebulaGraphConfig(nebulaGraphConfig)
                .build();
        if (!nebulaEnabled || !StringUtils.hasText(nebulaGraphConfig.getHost())) {
            log.warn("nebula graph disabled or host empty; skipping eager pool initialization");
            return nebulaGraphClient;
        }
        try {
            nebulaGraphClient.init();
        } catch (Exception e) {
            log.warn("nebula graph pool init failed at startup (will remain unavailable until restarted): {}", e.getMessage());
        }
        return nebulaGraphClient;
    }

}
