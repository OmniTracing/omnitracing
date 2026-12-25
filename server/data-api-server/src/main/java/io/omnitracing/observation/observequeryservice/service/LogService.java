package io.omnitracing.observation.observequeryservice.service;

import io.omnitracing.observation.core.model.log.LogDataResp;
import io.omnitracing.observation.observequeryservice.client.LogClient;
import io.omnitracing.observation.observequeryservice.model.log.LogFieldValuesData;
import io.omnitracing.observation.observequeryservice.model.log.LogFieldValuesRequest;
import io.omnitracing.observation.observequeryservice.model.log.LogQueryRequest;
import io.omnitracing.observation.observequeryservice.model.metric.ObserveBaseResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class LogService {

    private final LogClient logClient;

    /**
     * 查询日志数据（基于 observe-data-server）
     *
     * @param request 查询请求
     * @return 结构化日志数据列表
     */
    public List<LogDataResp> queryLogs(LogQueryRequest request) {
        return logClient.queryLogs(request);
    }

    /**
     * 查询日志字段去重值（基于 observe-data-server /v1/api_server/log/field_values）
     *
     * @param request 字段值查询请求
     * @return observe 统一响应
     */
    public ObserveBaseResponse<LogFieldValuesData> queryLogFieldValues(LogFieldValuesRequest request) {
        return logClient.queryLogFieldValues(request);
    }

    /**
     * 结构化查询日志数据（基于 observe-data-server /v2/query）
     *
     * @param request 结构化查询请求
     * @return 结构化日志数据列表
     */
    public List<LogDataResp> queryLogsStructured(io.omnitracing.observation.observequeryservice.model.log.LogStructuredQueryRequest request) {
        return logClient.queryLogsStructured(request);
    }

}
