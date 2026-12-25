package io.omnitracing.observation.observequeryservice.config;

import jakarta.annotation.PostConstruct;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import java.util.HashMap;
import java.util.Map;

@Data
@Configuration
@ConfigurationProperties(prefix = "app.auth")
public class ApiKeyProperties {

    private Map<String, ApiKeyConfig> apiKeys = new HashMap<>();

    private final Map<String, ApiKeyConfig> keyIndex = new HashMap<>();

    @PostConstruct
    public void init() {
        keyIndex.clear();
        for (Map.Entry<String, ApiKeyConfig> entry : apiKeys.entrySet()) {
            ApiKeyConfig config = entry.getValue();
            if (config.getCaller() == null || config.getCaller().isEmpty()) {
                config.setCaller(entry.getKey());
            }
            keyIndex.put(config.getKey(), config);
        }
    }

    public ApiKeyConfig findByApiKey(String apiKey) {
        return keyIndex.get(apiKey);
    }

    @Data
    public static class ApiKeyConfig {
        private String key;
        private String caller;
        private boolean requireUserName = false;
    }
}
