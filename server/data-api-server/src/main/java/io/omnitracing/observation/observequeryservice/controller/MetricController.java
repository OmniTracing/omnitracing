package io.omnitracing.observation.observequeryservice.controller;

import io.omnitracing.observation.observequeryservice.model.ApiResponse;
import io.omnitracing.observation.observequeryservice.model.metric.LabelValuesRequest;
import io.omnitracing.observation.observequeryservice.model.metric.MetricGroupResult;
import io.omnitracing.observation.observequeryservice.model.metric.MetricSeriesData;
import io.omnitracing.observation.observequeryservice.model.metric.MetricSeriesQueryRequest;
import io.omnitracing.observation.observequeryservice.service.MetricService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/metric")
@RequiredArgsConstructor
public class MetricController {

    private final MetricService metricService;

    @GetMapping("/groups")
    public ApiResponse<MetricGroupResult> listAllMetricGroups(
            @RequestParam(required = false, defaultValue = "") String targetId,
            @RequestParam(required = false, defaultValue = "SYSTEM") String source) {
        return ApiResponse.success(metricService.listAllMetricGroups(targetId, source));
    }

    @GetMapping("/reported-labels")
    public ApiResponse<Map<String, List<String>>> queryReportedLabels(
            @RequestParam(required = false, defaultValue = "") String targetId,
            @RequestParam String metricKeys) {
        return ApiResponse.success(metricService.queryReportedLabels(targetId, metricKeys));
    }

    @PostMapping("/label-values")
    public ApiResponse<Map<String, List<String>>> queryLabelValues(@RequestBody LabelValuesRequest request) {
        return ApiResponse.success(metricService.queryLabelValues(request));
    }

    @PostMapping("/query_range")
    public ApiResponse<MetricSeriesData> queryMetricSeries(@RequestBody MetricSeriesQueryRequest request) {
        return ApiResponse.success(metricService.queryMetricSeries(request));
    }
}
