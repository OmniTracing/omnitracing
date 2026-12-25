package io.omnitracing.observation.observequeryservice.controller;

import io.omnitracing.observation.core.model.trace.LLMConversationIdReq;
import io.omnitracing.observation.core.model.trace.TraceDetail;
import io.omnitracing.observation.core.model.trace.TraceQueryResult;
import io.omnitracing.observation.observequeryservice.model.ApiResponse;
import io.omnitracing.observation.observequeryservice.model.trace.TraceListQueryRequest;
import io.omnitracing.observation.observequeryservice.model.trace.TraceQueryRequest;
import io.omnitracing.observation.observequeryservice.model.trace.TraceResult;
import io.omnitracing.observation.observequeryservice.service.FrontendTraceService;
import io.omnitracing.observation.observequeryservice.service.TraceService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/trace")
@RequiredArgsConstructor
public class TraceController {

    private final TraceService traceService;
    private final FrontendTraceService frontendTraceService;

    /**
     * 查询 trace 列表（基于 observe-data-serve）
     */
    @PostMapping("/list")
    public ApiResponse<TraceQueryResult> queryTraceList(@RequestBody TraceListQueryRequest request) {
        return ApiResponse.success(traceService.queryTraceList(request));
    }

    /**
     * 获取 trace 详细数据（基于 observe-data-server）
     */
    @GetMapping("/data")
    public ApiResponse<TraceDetail> getTraceData(@RequestParam String traceId) {
        return ApiResponse.success(traceService.queryTraceDetail(traceId));
    }

    /**
     * 获取 trace 详情（基于 observe-data-server）
     */
    @GetMapping("/detail")
    public ApiResponse<TraceDetail> queryTraceDetail(@RequestParam String traceId) {
        return ApiResponse.success(traceService.queryTraceDetail(traceId));
    }

    /**
     * 获取 trace tag keys 列表（基于 observe-data-serve）
     */
    @GetMapping("/tag-keys")
    public ApiResponse<Object> listTagKeys(@RequestParam String namespace,
                                           @RequestParam String serviceName) {
        return ApiResponse.success(traceService.listTagKeys(namespace, serviceName));
    }

    /**
     * 获取前端 session trace（基于 observe-data-server 日志查询）
     */
    @GetMapping("/frontend/getTraceData")
    public ApiResponse<TraceDetail> getFrontendTraceData(
            @RequestParam(required = false, defaultValue = "prod") String namespace,
            @RequestParam(name = "service_name", required = false) String serviceName,
            @RequestParam(name = "trace_id") String traceId,
            @RequestParam(name = "start_time", required = false) Long startTime,
            @RequestParam(name = "end_time", required = false) Long endTime) {
        return ApiResponse.success(
                frontendTraceService.getTraceData(namespace, serviceName, traceId, startTime, endTime));
    }

    /**
     * 获取前端 UV 统计（基于 observe-data-server 日志 field_values）
     */
    @GetMapping("/frontend/uv-stats")
    public ApiResponse<Long> frontendUvStats(
            @RequestParam(required = false, defaultValue = "prod") String namespace,
            @RequestParam(name = "service_name", required = false) String serviceName,
            @RequestParam(name = "start_time", required = false) Long startTime,
            @RequestParam(name = "end_time", required = false) Long endTime) {
        return ApiResponse.success(
                frontendTraceService.getUvStats(namespace, serviceName, startTime, endTime));
    }

    /**
     * 查询LLM会话ID集合
     *
     * @param llmConversationIdReq
     * @return
     */
    @PostMapping("/find-conversation-ids")
    public ApiResponse<Object> findConversationIds(@RequestBody LLMConversationIdReq llmConversationIdReq) {
        return ApiResponse.success(traceService.findConversationIds(llmConversationIdReq));
    }
}
