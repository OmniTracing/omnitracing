package io.omnitracing.observation.observequeryservice.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import java.util.HashMap;
import java.util.Map;

@Data
@Configuration
@ConfigurationProperties(prefix = "app.datasource")
public class DataSourceProperties {

    private Map<String, DataSourceConfig> metric = new HashMap<>();
    private DataSourceConfig trace = new DataSourceConfig();
    private DataSourceConfig log = new DataSourceConfig();
    private DataSourceConfig incident = new DataSourceConfig();

    @Data
    public static class DataSourceConfig {
        private String url;
        private String token;
        private Map<String, String> headers = new HashMap<>();
    }
}
