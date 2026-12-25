package io.omnitracing.observation.observequeryservice.client;

import io.omnitracing.observation.core.model.trace.LLMConversationIdReq;
import io.omnitracing.observation.core.model.trace.TraceDetail;
import io.omnitracing.observation.core.model.trace.TraceQueryResult;
import io.omnitracing.observation.observequeryservice.model.metric.ObserveBaseResponse;
import io.omnitracing.observation.observequeryservice.model.trace.TraceListQueryRequest;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * 链路追踪数据客户端
 * - traceRestTemplate: 用于调用 Jaeger 接口
 * - metricRestTemplate: 用于调用 observe-data-serve 接口
 */
@Component
public class TraceClient {

    private final RestTemplate traceRestTemplate;
    private final RestTemplate observeRestTemplate;

    public TraceClient(@Qualifier("traceRestTemplate") RestTemplate traceRestTemplate,
                       @Qualifier("observeRestTemplate") RestTemplate observeRestTemplate) {
        this.traceRestTemplate = traceRestTemplate;
        this.observeRestTemplate = observeRestTemplate;
    }

    /**
     * 查询 trace 列表（observe-data-serve 接口）
     * 强类型映射为 TraceQueryResult
     *
     * @param request 包含 namespace、serviceName、cursor、limit、tags、startTime、endTime
     * @return observe 接口完整响应，data 为 TraceQueryResult
     */
    public ObserveBaseResponse<TraceQueryResult> queryTraceList(TraceListQueryRequest request) {
        ResponseEntity<ObserveBaseResponse<TraceQueryResult>> response = observeRestTemplate.exchange(
                "/v1/api_server/trace/query_trace_list", HttpMethod.POST,
                new HttpEntity<>(request),
                new ParameterizedTypeReference<ObserveBaseResponse<TraceQueryResult>>() {});
        return response.getBody();
    }

    /**
     * 根据 traceId 获取 trace 详细数据（observe-data-server 接口）
     * 强类型映射为 TraceDetail（包含 spans 与 processes）
     *
     * @param traceId trace ID
     * @return observe 接口完整响应，data 为 TraceDetail
     */
    public ObserveBaseResponse<TraceDetail> queryTraceDetail(String traceId) {
        String url = UriComponentsBuilder.fromPath("/v1/api_server/trace/get_trace_data")
                .queryParam("traceId", traceId)
                .toUriString();
        ResponseEntity<ObserveBaseResponse<TraceDetail>> response = observeRestTemplate.exchange(
                url, HttpMethod.GET, null,
                new ParameterizedTypeReference<ObserveBaseResponse<TraceDetail>>() {});
        return response.getBody();
    }

    /**
     * 获取 trace 详细数据（兼容旧方法名，强类型返回 TraceDetail）
     *
     * @param traceId trace ID
     * @return observe 接口完整响应，data 为 TraceDetail
     */
    public ObserveBaseResponse<TraceDetail> getTraceData(String traceId) {
        return queryTraceDetail(traceId);
    }

    /**
     * 获取 trace tag keys 列表（observe-data-serve 接口）
     *
     * @param namespace   命名空间
     * @param serviceName 服务名称
     * @return observe 接口完整响应，data 为 tag key 字符串列表
     */
    public ObserveBaseResponse<Object> listTagKeys(String namespace, String serviceName) {
        String url = UriComponentsBuilder.fromPath("/v1/api_server/trace/list_tag_keys")
                .queryParam("namespace", namespace)
                .queryParam("serviceName", serviceName)
                .toUriString();
        ResponseEntity<ObserveBaseResponse<Object>> response = observeRestTemplate.exchange(
                url, HttpMethod.GET, null,
                new ParameterizedTypeReference<ObserveBaseResponse<Object>>() {});
        return response.getBody();
    }

    /**
     * 查询会话ID列表
     *
     * @param request
     * @return
     */
    public ObserveBaseResponse<Object> findConversationIds(LLMConversationIdReq request) {
        ResponseEntity<ObserveBaseResponse<Object>> response = observeRestTemplate.exchange(
                "/v1/api_server/trace/query_llm_conversation_ids", HttpMethod.POST,
                new HttpEntity<>(request),
                new ParameterizedTypeReference<>() {
                });
        return response.getBody();
    }

}
