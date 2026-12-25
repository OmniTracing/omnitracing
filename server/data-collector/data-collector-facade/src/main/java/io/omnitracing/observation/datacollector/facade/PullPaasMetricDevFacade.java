package io.omnitracing.observation.datacollector.facade;

import com.tcd.infra.dto.response.BaseRpcResponse;

import java.util.Date;

/**
 * 拉取指标维护工具
 * @create 2025/4/23 17:07
 */
public interface PullPaasMetricDevFacade {

    /**
     *
     * @param taskId
     * @param shardIndex
     * @param shardTotal
     * @param startTime
     * @param endTime
     * @return
     */
    BaseRpcResponse<Boolean> pullPaasMetric(long taskId, int shardIndex, int shardTotal, Date startTime, Date endTime);
}
