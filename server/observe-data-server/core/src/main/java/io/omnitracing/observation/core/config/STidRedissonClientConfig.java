package io.omnitracing.observation.core.config;

import lombok.extern.slf4j.Slf4j;
import org.redisson.Redisson;
import org.redisson.api.RedissonClient;
import org.redisson.config.ClusterServersConfig;
import org.redisson.config.Config;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;

/**
 * Redisson client configuration for sampled traceId bloom lookups.
 */
@Configuration
@Slf4j
public class STidRedissonClientConfig {

    @Value("${sampled.trace.id.check.redisson.address:redis://redis:6379}")
    private String redissonAddress;

    @Value("${sampled.trace.id.check.redisson.password:}")
    private String redissonPassword;

    @Value("${sampled.trace.id.check.redisson.cluster:false}")
    private boolean redissonCluster;

    @Bean("STidRBloomRedisson")
    public RedissonClient createRedissonClient() {
        Config config = new Config();
        if (redissonCluster) {
            ClusterServersConfig clusterConfig = config.useClusterServers();
            clusterConfig.addNodeAddress(redissonAddress.split(","));
            if (StringUtils.hasText(redissonPassword)) {
                clusterConfig.setPassword(redissonPassword);
            }
            clusterConfig.setRetryAttempts(1);
            clusterConfig.setTimeout(100);
            clusterConfig.setConnectTimeout(1000);
            clusterConfig.setPingConnectionInterval(30000);
            clusterConfig.setScanInterval(5000);
            clusterConfig.setMasterConnectionMinimumIdleSize(8);
            clusterConfig.setMasterConnectionPoolSize(32);
            clusterConfig.setSlaveConnectionMinimumIdleSize(8);
            clusterConfig.setSlaveConnectionPoolSize(32);
        } else {
            var single = config.useSingleServer().setAddress(redissonAddress);
            if (StringUtils.hasText(redissonPassword)) {
                single.setPassword(redissonPassword);
            }
        }
        return Redisson.create(config);
    }
}
