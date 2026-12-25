package io.omnitracing.observation.observequeryservice.controller;

import io.omnitracing.observation.core.model.log.LogDataResp;
import io.omnitracing.observation.observequeryservice.model.ApiResponse;
import io.omnitracing.observation.observequeryservice.model.log.LogQueryRequest;
import io.omnitracing.observation.observequeryservice.service.LogService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/log")
@RequiredArgsConstructor
public class LogController {

    private final LogService logService;

    @GetMapping("/query_range")
    public ApiResponse<List<LogDataResp>> queryRange(@RequestParam String query,
                                                     @RequestParam Long start,
                                                     @RequestParam Long end,
                                                     @RequestParam(defaultValue = "100") Integer limit,
                                                     @RequestParam(defaultValue = "backward") String direction) {
        LogQueryRequest request = LogQueryRequest.builder()
                .query(query).start(start).end(end).limit(limit).direction(direction).sortType(1).build();
        return ApiResponse.success(logService.queryLogs(request));
    }

    @GetMapping("/query")
    public ApiResponse<List<LogDataResp>> queryLogs(@RequestParam String query,
                                                    @RequestParam(required = false) Long start,
                                                    @RequestParam(required = false) Long end,
                                                    @RequestParam(defaultValue = "100") Integer limit,
                                                    @RequestParam(defaultValue = "1") Integer sortType) {
        LogQueryRequest request = LogQueryRequest.builder()
                .query(query).start(start).end(end).limit(limit).sortType(sortType).build();
        return ApiResponse.success(logService.queryLogs(request));
    }
}
