package io.omnitracing.alerthub.config;

import lombok.extern.slf4j.Slf4j;
import org.redisson.Redisson;
import org.redisson.api.RedissonClient;
import org.redisson.config.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import static com.google.common.base.Preconditions.checkArgument;

@Configuration
@Slf4j
public class RedissonConfig {

    @Bean
    public RedissonClient redisson(@Value("${spring.redis-meta.host}") String hosts,
                                         @Value("${spring.redis-meta.password}") String password) {
        RedissonClient defaultRedissonClient;
        String resolvedPassword = (password != null && !password.isBlank()) ? password : null;
        log.info("RedissonConfig redissonClient init, hosts is {}", hosts);
        // 判断hosts是否包含',' 如果包含使用redisson集群模式，否则使用单机模式
        checkArgument(hosts != null && !hosts.isEmpty(), "redis hosts is empty");
        if (hosts.contains(",")) {
            Config config = new Config().setTransportMode(TransportMode.NIO);
            ClusterServersConfig clusterServersConfig = config.useClusterServers();
            for (String node : hosts.split(",")) {
                clusterServersConfig.addNodeAddress("redis://" + node);
            }
            if (resolvedPassword != null) {
                clusterServersConfig.setPassword(resolvedPassword);
            }
            clusterServersConfig.setReadMode(ReadMode.SLAVE);

            clusterServersConfig.setRetryAttempts(5);
            clusterServersConfig.setRetryInterval(1500);

            clusterServersConfig.setMasterConnectionPoolSize(64);
            clusterServersConfig.setSlaveConnectionPoolSize(64);

            clusterServersConfig.setSubscriptionMode(SubscriptionMode.SLAVE);
            clusterServersConfig.setSubscriptionsPerConnection(10);
            clusterServersConfig.setSubscriptionConnectionPoolSize(32);

            defaultRedissonClient = Redisson.create(config);
        } else {
            Config config = new Config().setTransportMode(TransportMode.NIO);
            SingleServerConfig single = config.useSingleServer().setAddress("redis://" + hosts)
                    .setDatabase(0)
                    .setRetryAttempts(5)
                    .setRetryInterval(1500)
                    .setConnectionPoolSize(64)
                    .setConnectionMinimumIdleSize(4)
                    .setSubscriptionsPerConnection(10)
                    .setSubscriptionConnectionPoolSize(32);
            if (resolvedPassword != null) {
                single.setPassword(resolvedPassword);
            }
            defaultRedissonClient = Redisson.create(config);
        }
        log.info("defaultRedissonClient is {}",defaultRedissonClient);
        return defaultRedissonClient;
    }
}
