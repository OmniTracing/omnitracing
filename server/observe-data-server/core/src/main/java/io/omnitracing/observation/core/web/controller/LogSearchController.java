package io.omnitracing.observation.core.web.controller;


import io.omnitracing.observation.core.common.base.BaseExceptionCode;
import io.omnitracing.observation.core.common.base.BusinessException;
import io.omnitracing.observation.core.common.base.BaseResponse;
import io.omnitracing.observation.core.service.LogSearchService;
import io.omnitracing.observation.core.storage.log.model.Facet;
import io.omnitracing.observation.core.storage.log.model.FieldValueHits;
import io.omnitracing.observation.core.storage.log.model.LogStats;
import io.omnitracing.observation.core.web.request.LogFieldValuesRequest;
import io.omnitracing.observation.core.web.request.LogQueryHitsRequest;
import io.omnitracing.observation.core.web.request.LogQueryRequest;
import io.omnitracing.observation.core.web.response.LogDataResp;
import io.omnitracing.observation.core.web.response.LogHitsStatResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 *  Test API
 *  curl --location 'http://localhost:8080/v1/api_server/log/logquery'
 */
@RestController
@RequestMapping("/v1/api_server/log")
public class LogSearchController {

    private static final Logger logger = LoggerFactory.getLogger(LogSearchController.class);

    private final LogSearchService logSearchService;

    public LogSearchController(LogSearchService logSearchService) {
        this.logSearchService = logSearchService;
    }

    /**
     * 字段摘要
     */
    @GetMapping(value = "/field_names")
    public Mono<BaseResponse<FieldValueHits>> fieldNames(LogQueryRequest request) {
        return logSearchService.fieldNames(request)
                .map(BaseResponse::build)
                .onErrorResume(t -> {
                    String code = BaseExceptionCode.SYSTEM_EXCEPTION.getCode();
                    if (t instanceof BusinessException) {
                        String bizCode = ((BusinessException) t).getCode();
                        if (bizCode != null) {
                            code = bizCode;
                        }
                    }
                    return Mono.just(BaseResponse.build(code, t.getMessage()));
                });
    }

    @GetMapping(value = "/field_values")
    public Mono<BaseResponse<FieldValueHits>> fieldValues(LogFieldValuesRequest request) {
        return logSearchService.fieldValues(request)
                .map(BaseResponse::build)
                .onErrorResume(t -> {
                    String code = BaseExceptionCode.SYSTEM_EXCEPTION.getCode();
                    if (t instanceof BusinessException) {
                        String bizCode = ((BusinessException) t).getCode();
                        if (bizCode != null) {
                            code = bizCode;
                        }
                    }
                    return Mono.just(BaseResponse.build(code, t.getMessage()));
                });
    }

    @GetMapping(value = "/query", produces = MediaType.APPLICATION_STREAM_JSON_VALUE)
    public Flux<LogDataResp> fetchLog(LogQueryRequest request) {
        return logSearchService.queryLogs(request);
    }

    @GetMapping(value = "/tail", produces = MediaType.APPLICATION_STREAM_JSON_VALUE)
    public Flux<LogDataResp> tail(LogQueryRequest request) {
        return logSearchService.liveTail(request);
    }

    @GetMapping(value = "/hitstat")
    public Mono<BaseResponse<LogHitsStatResponse>> hitstat(LogQueryHitsRequest request) {
        return logSearchService.hitsStats(request)
                .map(BaseResponse::build)
                .onErrorResume(t -> {
                    String code = BaseExceptionCode.SYSTEM_EXCEPTION.getCode();
                    if (t instanceof BusinessException) {
                        String bizCode = ((BusinessException) t).getCode();
                        if (bizCode != null) {
                            code = bizCode;
                        }
                    }
                    return Mono.just(BaseResponse.build(code, t.getMessage()));
                });
    }

    @GetMapping(value = "/facets")
    public Mono<BaseResponse<Facet>> facets(LogQueryRequest request) {
        // max_values_per_field, max_value_len, keep_const_fields
        return logSearchService.facets(request)
                .map(BaseResponse::build)
                .onErrorResume(t -> {
                    String code = BaseExceptionCode.SYSTEM_EXCEPTION.getCode();
                    if (t instanceof BusinessException) {
                        String bizCode = ((BusinessException) t).getCode();
                        if (bizCode != null) {
                            code = bizCode;
                        }
                    }
                    return Mono.just(BaseResponse.build(code, t.getMessage()));
                });
    }

    @GetMapping(value = "/streams")
    public Mono<BaseResponse<FieldValueHits>> streams(LogQueryRequest request) {
        return logSearchService.streams(request)
                .map(BaseResponse::build)
                .onErrorResume(t -> {
                    String code = BaseExceptionCode.SYSTEM_EXCEPTION.getCode();
                    if (t instanceof BusinessException) {
                        String bizCode = ((BusinessException) t).getCode();
                        if (bizCode != null) {
                            code = bizCode;
                        }
                    }
                    return Mono.just(BaseResponse.build(code, t.getMessage()));
                });
    }

    // TODO range_stats 用于配置日志告警时，根据检测规则渲染趋势图
    @GetMapping(value = "/range_stats")
    public Mono<BaseResponse<FieldValueHits> > rangeStats(LogQueryRequest request) {

        return Mono.empty();
    }

    /**
     * _time:<3m检测窗口> <service.name : gateway-service AND service.namespace : uat 默认条件> AND <severity: "ERROR" 匹配条件> | <自动补全: stats by (service.name) count(*) as res>
     * Eg:
     *  ql =  _time: 3m service.name: gateway-service AND service.namespace: prod AND severity: "ERROR" | stats by (service.name, service.instance.id) count() as hitlogs | filter hitlogs:> 0
     */
    @PostMapping(value = "/stats_vector_query")
    public Mono<LogStats> statsVectorQuery(LogQueryRequest request) {
        logger.info("statsVectorQuery request: {}", request);

        return logSearchService.statsVectorQuery(request.getQuery());
    }

//    @GetMapping(value = "/stats_range_query")
//    public Mono<LogStats> statsRangeQuery(@RequestParam("query") String query) {
//        return logSearchService.statsRangeQuery(query);
//    }

}