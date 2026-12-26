package io.omnitracing.observation.observequeryservice.config;

import io.omnitracing.observation.observequeryservice.config.DataSourceProperties.DataSourceConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.restclient.RestTemplateBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpRequest;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.lang.NonNull;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestTemplate;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Downstream HTTP client configuration using Kubernetes Service DNS URLs (Polaris/L5 removed).
 */
@Slf4j
@Configuration
@RequiredArgsConstructor
public class HttpClientConfig {

    private final DataSourceProperties dataSourceProperties;

    @Value("${observe.data.server.url:http://observe-data-server:8080}")
    private String observeDataServerUrl;

    @Value("${alerthub.server.url:http://alerthub:8080}")
    private String alerthubServerUrl;

    @Value("${ui.console.url:http://ui-console:17000}")
    private String uiConsoleUrl;

    @Bean("commonRestTemplate")
    public RestTemplate commonRestTemplate() {
        return new RestTemplateBuilder().build();
    }

    @Bean("observeRestTemplate")
    public RestTemplate observeRestTemplate() {
        DataSourceConfig config = dataSourceProperties.getMetric().get("prometheus");
        List<ClientHttpRequestInterceptor> interceptors = new ArrayList<>();
        if (config != null) {
            interceptors.add(createHeaderInterceptor(config));
        }
        RestTemplate restTemplate = new RestTemplateBuilder()
                .rootUri(resolveBaseUrl(config, observeDataServerUrl))
                .build();
        restTemplate.setInterceptors(interceptors);
        return restTemplate;
    }

    @Bean("nightingaleRestTemplate")
    public RestTemplate nightingaleRestTemplate() {
        DataSourceConfig config = dataSourceProperties.getMetric().get("nightingale");
        List<ClientHttpRequestInterceptor> interceptors = new ArrayList<>();
        interceptors.add(createHeaderInterceptor(config));
        interceptors.add((request, body, execution) -> {
            if (config != null && StringUtils.hasText(config.getToken())
                    && !StringUtils.hasText(request.getHeaders().getFirst("X-OpenApi-Token"))) {
                request.getHeaders().set("X-OpenApi-Token", config.getToken());
            }
            if (!StringUtils.hasText(request.getHeaders().getFirst("X-Project-Id"))) {
                request.getHeaders().set("X-Project-Id", "1");
            }
            return execution.execute(request, body);
        });
        RestTemplate restTemplate = new RestTemplateBuilder()
                .rootUri(resolveBaseUrl(config, uiConsoleUrl))
                .build();
        restTemplate.setInterceptors(interceptors);
        return restTemplate;
    }

    @Bean("traceRestTemplate")
    public RestTemplate traceRestTemplate() {
        return createRestTemplate(dataSourceProperties.getTrace(), observeDataServerUrl);
    }

    @Bean("logRestTemplate")
    public RestTemplate logRestTemplate() {
        return createRestTemplate(dataSourceProperties.getLog(), observeDataServerUrl);
    }

    @Bean("incidentRestTemplate")
    public RestTemplate incidentRestTemplate() {
        DataSourceConfig config = dataSourceProperties.getIncident();
        ClientHttpRequestInterceptor tokenInterceptor = (request, body, execution) -> {
            if (config != null && StringUtils.hasText(config.getToken())) {
                request.getHeaders().set("X-Access-Token", config.getToken());
            }
            return execution.execute(request, body);
        };
        RestTemplate restTemplate = new RestTemplateBuilder()
                .rootUri(resolveBaseUrl(config, alerthubServerUrl))
                .build();
        restTemplate.setInterceptors(List.of(tokenInterceptor));
        return restTemplate;
    }

    private RestTemplate createRestTemplate(DataSourceConfig config, String fallbackUrl) {
        List<ClientHttpRequestInterceptor> interceptors = new ArrayList<>();
        interceptors.add(createHeaderInterceptor(config));
        RestTemplate restTemplate = new RestTemplateBuilder()
                .rootUri(resolveBaseUrl(config, fallbackUrl))
                .build();
        restTemplate.setInterceptors(interceptors);
        return restTemplate;
    }

    private static String resolveBaseUrl(DataSourceConfig config, String fallbackUrl) {
        if (config != null && StringUtils.hasText(config.getUrl())) {
            return config.getUrl().trim();
        }
        return fallbackUrl;
    }

    private ClientHttpRequestInterceptor createHeaderInterceptor(DataSourceConfig config) {
        return new ClientHttpRequestInterceptor() {
            @Override
            @NonNull
            public ClientHttpResponse intercept(@NonNull HttpRequest request, @NonNull byte[] body,
                                                @NonNull ClientHttpRequestExecution execution) throws IOException {
                if (config != null && StringUtils.hasText(config.getToken())) {
                    request.getHeaders().set("Authorization", "Bearer " + config.getToken());
                }
                if (config != null && config.getHeaders() != null) {
                    for (Map.Entry<String, String> entry : config.getHeaders().entrySet()) {
                        request.getHeaders().set(entry.getKey(), entry.getValue());
                    }
                }
                return execution.execute(request, body);
            }
        };
    }
}
