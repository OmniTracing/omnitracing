package io.omnitracing.observation.observequeryservice.client;

import io.omnitracing.observation.observequeryservice.model.metric.MetricGroupResult;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * 夜莺客户端，使用 RestTemplate 调用夜莺 OpenAPI
 */
@Component
public class NightingaleClient {

    private final RestTemplate restTemplate;

    public NightingaleClient(@Qualifier("nightingaleRestTemplate") RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    public MetricGroupResult listMetricGroups(String targetId, String source, Integer current, Integer pageSize) {
        return listMetricGroups(targetId, source, null, current, pageSize);
    }

    public MetricGroupResult listMetricGroups(String targetId, String source, String category, Integer current, Integer pageSize) {
        UriComponentsBuilder builder = UriComponentsBuilder.fromPath("/api/n9e/openApi/metric-group/list")
                .queryParam("targetId", targetId)
                .queryParam("source", source)
                .queryParam("pageNo", current)
                .queryParam("current", current)
                .queryParam("pageSize", pageSize);
        if (category != null && !category.trim().isEmpty()) {
            builder.queryParam("category", category.trim());
        }
        return restTemplate.getForObject(builder.toUriString(), MetricGroupResult.class);
    }
}
