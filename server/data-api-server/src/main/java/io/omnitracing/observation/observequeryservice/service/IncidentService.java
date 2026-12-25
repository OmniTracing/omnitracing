package io.omnitracing.observation.observequeryservice.service;

import io.omnitracing.observation.observequeryservice.client.IncidentClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 故障详情服务
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class IncidentService {

    private final IncidentClient incidentClient;

    /**
     * 查询故障详情
     *
     * @param incidentId 故障ID
     * @return 原始 JSON 响应，直接透传
     */
    public Object getIncidentInfo(String incidentId) {
        log.info("查询故障详情: incidentId={}", incidentId);
        return incidentClient.getIncidentInfo(incidentId);
    }
}
