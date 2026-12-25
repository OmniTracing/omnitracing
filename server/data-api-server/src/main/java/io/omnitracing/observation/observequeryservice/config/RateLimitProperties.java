package io.omnitracing.observation.observequeryservice.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import java.util.HashMap;
import java.util.Map;

// QPS优先级: userLimits > callerLimits > defaultQps
@Data
@Configuration
@ConfigurationProperties(prefix = "app.rate-limit")
public class RateLimitProperties {

    private boolean enabled = true;
    private double defaultQps = 10;
    private Map<String, Double> callerLimits = new HashMap<>();
    private Map<String, Double> userLimits = new HashMap<>();

    public double getCallerQps(String caller) {
        return callerLimits.getOrDefault(caller, defaultQps);
    }

    public Double getUserQps(String userName) {
        return userLimits.get(userName);
    }
}
