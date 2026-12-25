package io.omnitracing.observation.core.config;

import lombok.Data;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;

/**
 * @date 2026/8/10
 * @description NebulaGraph连接配置
 */
@Data
@Configuration
public class NebulaGraphConfig {

    @Value("${omnitracing.observation.nebula.host:}")
    private String host;

    @Value("${omnitracing.observation.nebula.port:9669}")
    private int port;

    @Value("${omnitracing.observation.nebula.username:}")
    private String username;

    @Value("${omnitracing.observation.nebula.password:}")
    private String password;

    @Value("${omnitracing.observation.nebula.space:common}")
    private String space;

    @Value("${omnitracing.observation.nebula.max.connections:50}")
    private int maxConnections;
}
