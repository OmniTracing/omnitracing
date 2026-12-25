package io.omnitracing.observation.core.web.controller;

import io.omnitracing.observation.core.service.LogSearchService;
import io.omnitracing.observation.core.service.StructuredLogQueryTranslator;
import io.omnitracing.observation.core.web.request.LogQueryRequest;
import io.omnitracing.observation.core.web.request.LogStructuredQueryRequest;
import io.omnitracing.observation.core.web.response.LogDataResp;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;

/**
 * Structured log query v2 endpoint (D-04 contract parity with data-api-server).
 */
@RestController
@RequestMapping("/v2/api_server/log")
public class LogSearchV2Controller {

    private final LogSearchService logSearchService;

    public LogSearchV2Controller(LogSearchService logSearchService) {
        this.logSearchService = logSearchService;
    }

    @PostMapping(value = "/queryLogs", produces = MediaType.APPLICATION_STREAM_JSON_VALUE)
    public Flux<LogDataResp> queryLogs(@RequestBody LogStructuredQueryRequest request) {
        LogStructuredQueryRequest safeRequest = request != null ? request : new LogStructuredQueryRequest();
        LogQueryRequest logQueryRequest = StructuredLogQueryTranslator.toLogQueryRequest(safeRequest);
        return logSearchService.queryLogs(logQueryRequest);
    }
}
