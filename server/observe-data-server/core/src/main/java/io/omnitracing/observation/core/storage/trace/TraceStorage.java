package io.omnitracing.observation.core.storage.trace;

import io.omnitracing.observation.core.model.trace.LLMConversationIdReq;
import io.omnitracing.observation.core.model.trace.TraceDetail;
import io.omnitracing.observation.core.model.trace.TraceQueryResult;
import io.omnitracing.observation.core.model.trace.TraceSpanQueryRequest;

import java.util.List;
import java.util.Map;

/**
 * @create 2025/12/29 16:33
 * @description Trace 数据存储查询接口
 */
public interface TraceStorage {

    /**
     * 根据查询条件获取 trace 概要信息列表
     *
     * @param request 查询参数
     * @return TraceQueryResult 包含 trace 概要信息和分页游标
     */
    TraceQueryResult queryTraceBriefList(TraceSpanQueryRequest request);

    /**
     * 根据 traceId 获取 trace 详情（包含所有 span 和 process 信息）
     *
     * @param traceId traceId
     * @return TraceDetail Jaeger 格式的 trace 详情
     */
    TraceDetail queryTraceDetail(String traceId);

    /**
     * 获取指定 namespace 和 serviceName 下的所有 tag key 列表
     * 只统计最近 1 小时内的数据，避免数据量过大导致超时
     *
     * @param namespace   命名空间
     * @param serviceName 服务名称
     * @return tag key 列表
     */
    List<String> listTagKeys(String namespace, String serviceName);

    /**
     * Query distinct LLM conversation IDs from trace spans within the requested window.
     */
    Map<String, Object> queryLlmConversationIds(LLMConversationIdReq request);
}
