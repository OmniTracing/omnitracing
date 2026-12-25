package io.omnitracing.observation.core.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.client.ExchangeStrategies;
import org.springframework.web.reactive.function.client.WebClient;

@Configuration
public class LogStorageConfig {

    @Value("${log.storage.project.id:0}")
    private String projectId;

    @Value("${log.storage.account.id:0}")
    private String accountId;

    @Value("${log.storage.base-url:http://victoria-logs:9428/select/logsql}")
    private String logStorageBaseUrl;

    @Bean
    public WebClient logStorageClient() {
        return WebClient.builder()
                .baseUrl(logStorageBaseUrl.trim())
                .exchangeStrategies(ExchangeStrategies.builder()
                        .codecs(configurer -> configurer
                                .defaultCodecs()
                                .maxInMemorySize(10 * 1024 * 1024))
                        .build())
                .defaultHeader("Projectid", projectId)
                .defaultHeader("Accountid", accountId)
                .build();
    }
}
