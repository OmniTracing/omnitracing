package io.omnitracing.observation.datacollector.web.service;

import io.omnitracing.observation.datacollector.web.dto.PullPaasMetricRetryDTO;

/**
 * @create 2025/4/23 16:26
 */
public interface PullPaasMetricService {

    /**
     * 拉取paas指标
     *
     * @param retryDTO
     * @param count
     */
    void pullPaasMetric(PullPaasMetricRetryDTO retryDTO);

    /**
     * 失败重试
     */
    Boolean retryPullPaasMetric(String bizId, PullPaasMetricRetryDTO retryDTO);
}
