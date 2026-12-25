package io.omnitracing.observation.datacollector.web.config;

import lombok.extern.slf4j.Slf4j;
import org.redisson.Redisson;
import org.redisson.api.RedissonClient;
import org.redisson.config.ClusterServersConfig;
import org.redisson.config.Config;
import org.redisson.config.ReadMode;
import org.redisson.config.SubscriptionMode;
import org.redisson.config.TransportMode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import static com.google.common.base.Preconditions.checkArgument;

/**
 * Redisson client configuration backed by standard {@code spring.redis.*} properties.
 */
@Configuration
@Slf4j
public class RedissonConfig {

    @Bean
    public RedissonClient redisson(@Value("${spring.redis.host:localhost}") String hosts,
                                   @Value("${spring.redis.port:6379}") int port,
                                   @Value("${spring.redis.password:}") String password,
                                   @Value("${spring.redis.database:0}") int database) {
        log.info("RedissonConfig init, hosts={}, database={}", hosts, database);
        checkArgument(hosts != null && !hosts.isEmpty(), "redis hosts is empty");
        String effectivePassword = (password != null && !password.isEmpty()) ? password : null;
        Config config = hosts.contains(",")
                ? buildClusterConfig(hosts, port, effectivePassword)
                : buildSingleConfig(hosts.trim(), port, effectivePassword, database);
        return Redisson.create(config);
    }

    private static Config buildClusterConfig(String hosts, int port, String password) {
        Config config = new Config().setTransportMode(TransportMode.NIO);
        ClusterServersConfig cluster = config.useClusterServers();
        for (String node : hosts.split(",")) {
            cluster.addNodeAddress(formatAddress(node.trim(), port));
        }
        if (password != null) {
            cluster.setPassword(password);
        }
        cluster.setReadMode(ReadMode.SLAVE)
                .setRetryAttempts(5)
                .setRetryInterval(1500)
                .setMasterConnectionPoolSize(64)
                .setSlaveConnectionPoolSize(64)
                .setSubscriptionMode(SubscriptionMode.SLAVE)
                .setSubscriptionsPerConnection(10)
                .setSubscriptionConnectionPoolSize(32);
        return config;
    }

    private static Config buildSingleConfig(String host, int port, String password, int database) {
        Config config = new Config().setTransportMode(TransportMode.NIO);
        var single = config.useSingleServer()
                .setAddress(formatAddress(host, port))
                .setDatabase(database)
                .setRetryAttempts(5)
                .setRetryInterval(1500)
                .setConnectionPoolSize(32)
                .setConnectionMinimumIdleSize(2)
                .setSubscriptionsPerConnection(10)
                .setSubscriptionConnectionPoolSize(16);
        if (password != null) {
            single.setPassword(password);
        }
        return config;
    }

    private static String formatAddress(String host, int port) {
        return host.contains(":") ? "redis://" + host : "redis://" + host + ":" + port;
    }
}
