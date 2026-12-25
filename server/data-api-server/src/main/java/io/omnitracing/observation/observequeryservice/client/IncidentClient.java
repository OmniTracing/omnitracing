package io.omnitracing.observation.observequeryservice.client;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

/**
 * 故障详情客户端，使用 RestTemplate 调用 AlertHub OpenAPI
 */
@Component
public class IncidentClient {

    private final RestTemplate restTemplate;

    public IncidentClient(@Qualifier("incidentRestTemplate") RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    /**
     * 查询故障详情
     *
     * @param incidentId 故障ID
     * @return 原始 JSON 响应，直接透传
     */
    public Object getIncidentInfo(String incidentId) {
        String url = "/openapi/incident/info/" + incidentId;
        return restTemplate.getForObject(url, Object.class);
    }
}
