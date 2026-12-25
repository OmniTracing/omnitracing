package io.omnitracing.observation.observequeryservice.service;

import io.omnitracing.observation.core.model.trace.LLMConversationIdReq;
import io.omnitracing.observation.core.model.trace.TraceDetail;
import io.omnitracing.observation.core.model.trace.TraceQueryResult;
import io.omnitracing.observation.observequeryservice.client.TraceClient;
import io.omnitracing.observation.observequeryservice.exception.ServiceException;
import io.omnitracing.observation.observequeryservice.model.metric.ObserveBaseResponse;
import io.omnitracing.observation.observequeryservice.model.trace.TraceListQueryRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class TraceService {

    private final TraceClient traceClient;
    /**
     * 查询 trace 列表（observe-data-serve 接口）
     * 返回 TraceQueryResult 结构（包含 traceId -> TraceBriefInfo 有序 Map 及分页游标）
     *
     * @param request 包含 namespace、serviceName、cursor、limit、tags、startTime、endTime
     * @return trace 列表数据（TraceQueryResult）
     */
    public TraceQueryResult queryTraceList(TraceListQueryRequest request) {
        if (request != null) {
            // 时间戳毫秒单位安全归一化（若传入的是秒级时间戳则转换为毫秒，observe-data-server ES 索引按 startTimeMillis 毫秒过滤）
            if (request.getStartTime() != null && request.getStartTime() > 0 && request.getStartTime() < 100_000_000_000L) {
                request.setStartTime(request.getStartTime() * 1000L);
            }
            if (request.getEndTime() != null && request.getEndTime() > 0 && request.getEndTime() < 100_000_000_000L) {
                request.setEndTime(request.getEndTime() * 1000L);
            }
        }
        log.info("查询trace列表: namespace={}, serviceName={}, startTime={}, endTime={}, limit={}",
                request != null ? request.getNamespace() : null,
                request != null ? request.getServiceName() : null,
                request != null ? request.getStartTime() : null,
                request != null ? request.getEndTime() : null,
                request != null ? request.getLimit() : null);
        ObserveBaseResponse<TraceQueryResult> result = traceClient.queryTraceList(request);
        checkObserveResponse(result, "查询trace列表");
        return result.getData();
    }

    /**
     * 查询 trace 详细数据（observe-data-server 接口）
     * 返回结构化的 TraceDetail（包含 spans 与 processes）
     *
     * @param traceId trace ID
     * @return trace 详细数据（TraceDetail）
     */
    public TraceDetail queryTraceDetail(String traceId) {
        log.info("查询trace详情: traceId={}", traceId);
        ObserveBaseResponse<TraceDetail> result = traceClient.queryTraceDetail(traceId);
        checkObserveResponse(result, "查询trace详情");
        return result.getData();
    }

    /**
     * 获取 trace 详细数据（兼容旧方法名，返回 TraceDetail）
     *
     * @param traceId trace ID
     * @return trace 详细数据（TraceDetail）
     */
    public TraceDetail getTraceData(String traceId) {
        return queryTraceDetail(traceId);
    }

    /**
     * 获取 trace tag keys 列表（observe-data-serve 接口）
     *
     * @param namespace   命名空间
     * @param serviceName 服务名称
     * @return tag key 字符串列表（仅返回 data 部分）
     */
    public Object listTagKeys(String namespace, String serviceName) {
        log.info("获取trace tag keys: namespace={}, serviceName={}", namespace, serviceName);
        ObserveBaseResponse<Object> result = traceClient.listTagKeys(namespace, serviceName);
        checkObserveResponse(result, "获取trace tag keys");
        return result.getData();
    }

    /**
     * 查询会话ID
     * @param request
     * @return
     */
    public Object findConversationIds(LLMConversationIdReq request) {
        log.info("查询LLM会话ID集合: llmConversationIdReq={}", request);
        ObserveBaseResponse<Object> result = traceClient.findConversationIds(request);
        checkObserveResponse(result, "查询会话ID");
        return result.getData();
    }

    /**
     * 校验 observe-data-serve 接口返回结果，code 不等于 "0" 时记录错误日志并抛出异常
     *
     * @param response  observe 接口返回的响应对象
     * @param operation 操作描述，用于日志输出
     */
    private void checkObserveResponse(ObserveBaseResponse<?> response, String operation) {
        if (response == null) {
            log.error("{}失败: observe-data-serve 返回为空", operation);
            throw new ServiceException(500, operation + "失败: observe-data-serve 返回为空");
        }
        if (!response.isOk()) {
            log.error("{}失败: code={}, message={}, traceId={}",
                    operation, response.getCode(), response.getMessage(), response.getTraceId());
            throw new ServiceException(500, operation + "失败: " + response.getMessage());
        }
    }
}
