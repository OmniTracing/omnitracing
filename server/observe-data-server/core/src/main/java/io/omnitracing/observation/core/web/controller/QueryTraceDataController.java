package io.omnitracing.observation.core.web.controller;

import io.omnitracing.observation.core.common.base.BaseExceptionCode;
import io.omnitracing.observation.core.common.base.BusinessException;
import io.omnitracing.observation.core.common.base.BaseResponse;
import io.omnitracing.observation.core.model.trace.LLMConversationIdReq;
import io.omnitracing.observation.core.model.trace.TraceDetail;
import io.omnitracing.observation.core.model.trace.TraceQueryResult;
import io.omnitracing.observation.core.model.trace.TraceSpanQueryRequest;
import io.omnitracing.observation.core.storage.trace.SampledTraceIdBloomStorage;
import io.omnitracing.observation.core.storage.trace.TraceStorage;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * @create 2025/12/29 17:12
 * @description TODO
 */
@RestController
@RequestMapping("/v1/api_server/trace")
public class QueryTraceDataController {
    @Autowired
    private SampledTraceIdBloomStorage redissonBloomTraceIdStorage;

    @Autowired
    private TraceStorage traceStorage;

    @GetMapping("/check_trace_id_sampled")
    public BaseResponse<Map<String, Object>> checkTraceIdSampled(@RequestParam(value = "traceId") String traceId,
                                                                 @RequestParam("time")Long time) {
        long startTime = System.currentTimeMillis();
        Boolean res = redissonBloomTraceIdStorage.checkTraceIdSample(traceId,time);
        long cosTime = System.currentTimeMillis() - startTime;

        Map<String, Object> result = new HashMap<>();
        result.put("sampled", res);
        result.put("costTime(ms)", cosTime);
        return BaseResponse.build(result);
    }

    /**
     * 查询 trace 概要信息列表
     * 根据 namespace、service_name、span_name、tags、时间范围、耗时范围等条件查询
     *
     * @param request 查询参数
     * @return traceId -> TraceBriefInfo 的有序 Map
     */
    @PostMapping("/query_trace_list")
    public BaseResponse<TraceQueryResult> queryTraceBriefList(
            @RequestBody TraceSpanQueryRequest request) {
        // 参数校验
        if (request == null) {
            throw new BusinessException(BaseExceptionCode.PARAM_ERROR.getCode(), "请求参数不能为空");
        }
        if (!StringUtils.hasText(request.getNamespace())) {
            throw new BusinessException(BaseExceptionCode.PARAM_ERROR.getCode(), "namespace 不能为空");
        }
        if (!StringUtils.hasText(request.getServiceName())) {
            throw new BusinessException(BaseExceptionCode.PARAM_ERROR.getCode(), "service_name 不能为空");
        }
        if (request.getStartTime() == null || request.getEndTime() == null) {
            throw new BusinessException(BaseExceptionCode.PARAM_ERROR.getCode(), "start_time 和 end_time 不能为空");
        }
        if (request.getStartTime() > request.getEndTime()) {
            throw new BusinessException(BaseExceptionCode.PARAM_ERROR.getCode(), "start_time 不能大于 end_time");
        }
        if (request.getLimit() < 1 || request.getLimit() > 100) {
            throw new BusinessException(BaseExceptionCode.PARAM_ERROR.getCode(), "limit 范围必须在 1~100 之间");
        }
        TraceQueryResult result = traceStorage.queryTraceBriefList(request);
        return BaseResponse.build(result);
    }

    /**
     * 根据 traceId 获取 trace 详情
     * 返回 Jaeger UI 格式的数据（包含 spans、processes）
     *
     * @param traceId traceId
     * @return TraceDetail
     */
    @GetMapping("/get_trace_data")
    public BaseResponse<TraceDetail> queryTraceDetail(@RequestParam("traceId") String traceId) {
        // 参数校验
        if (!StringUtils.hasText(traceId)) {
            throw new BusinessException(BaseExceptionCode.PARAM_ERROR.getCode(), "traceId 不能为空");
        }
        TraceDetail result = traceStorage.queryTraceDetail(traceId);
        return BaseResponse.build(result);
    }

    /**
     * 获取指定条件下 trace 数据中的所有 tag key 列表
     * 只统计最近 1 小时内的数据
     *
     * @param namespace   命名空间
     * @param serviceName 服务名称（必填）
     * @return tag key 列表
     */
    @GetMapping("/list_tag_keys")
    public BaseResponse<List<String>> listTagKeys(
            @RequestParam(value = "namespace", required = false) String namespace,
            @RequestParam("serviceName") String serviceName) {
        // 参数校验
        if (!StringUtils.hasText(serviceName)) {
            throw new BusinessException(BaseExceptionCode.PARAM_ERROR.getCode(), "serviceName 不能为空");
        }
        List<String> result = traceStorage.listTagKeys(namespace, serviceName);
        return BaseResponse.build(result);
    }

    /**
     * Query distinct LLM conversation IDs (D-04 contract parity with data-api-server).
     */
    @PostMapping("/query_llm_conversation_ids")
    public BaseResponse<Map<String, Object>> queryLlmConversationIds(@RequestBody LLMConversationIdReq request) {
        if (request == null || !StringUtils.hasText(request.getServiceName())) {
            throw new BusinessException(BaseExceptionCode.PARAM_ERROR.getCode(), "serviceName 不能为空");
        }
        if (request.getStartTime() > 0 && request.getEndTime() > 0 && request.getStartTime() > request.getEndTime()) {
            throw new BusinessException(BaseExceptionCode.PARAM_ERROR.getCode(), "startTime 不能大于 endTime");
        }
        Map<String, Object> result = traceStorage.queryLlmConversationIds(request);
        return BaseResponse.build(result);
    }
}