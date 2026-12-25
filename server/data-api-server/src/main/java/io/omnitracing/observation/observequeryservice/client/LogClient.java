package io.omnitracing.observation.observequeryservice.client;

import tools.jackson.databind.ObjectMapper;
import io.omnitracing.observation.core.model.log.LogDataResp;
import io.omnitracing.observation.observequeryservice.model.log.LogFieldValuesData;
import io.omnitracing.observation.observequeryservice.model.log.LogFieldValuesRequest;
import io.omnitracing.observation.observequeryservice.model.log.LogQueryRequest;
import io.omnitracing.observation.observequeryservice.model.log.LogStructuredQueryRequest;
import io.omnitracing.observation.observequeryservice.model.metric.ObserveBaseResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 日志数据客户端，通过 Polaris 调用 observe-data-server 的 LogSearchController 接口
 */
@Slf4j
@Component
public class LogClient {

    private static final int MAX_FIELD_VALUES_LIMIT = 10000;

    private final RestTemplate observeRestTemplate;
    private final ObjectMapper objectMapper;

    public LogClient(@Qualifier("observeRestTemplate") RestTemplate observeRestTemplate,
                     @Autowired(required = false) ObjectMapper objectMapper) {
        this.observeRestTemplate = observeRestTemplate;
        this.objectMapper = objectMapper != null ? objectMapper : new ObjectMapper();
    }

    /**
     * 查询日志数据（observe-data-server /v1/api_server/log/query 接口，流式返回 LogDataResp）
     *
     * @param request 查询请求
     * @return 日志列表
     */
    public List<LogDataResp> queryLogs(LogQueryRequest request) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("query", request.getQuery());
        params.put("start", request.getStart());
        params.put("end", request.getEnd());
        params.put("limit", request.getLimit());
        params.put("offset", request.getOffset());
        params.put("sortType", request.getSortType());
        String url = buildFormUrl("/v1/api_server/log/query", params);

        List<LogDataResp> results = new ArrayList<>();
        try {
            URI uri = URI.create(url);
            observeRestTemplate.execute(uri, HttpMethod.GET, null, response -> {
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(response.getBody(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        line = line.trim();
                        if (!line.isEmpty()) {
                            try {
                                LogDataResp logData = objectMapper.readValue(line, LogDataResp.class);
                                if (logData != null) {
                                    results.add(logData);
                                }
                            } catch (Exception e) {
                                log.warn("解析单行日志响应失败: {}", line, e);
                            }
                        }
                    }
                }
                return results;
            });
        } catch (Exception e) {
            log.error("调用 observe-data-server 日志查询接口异常, url={}", url, e);
            throw new RuntimeException("调用底层日志服务失败: " + e.getMessage(), e);
        }
        return results;
    }

    /**
     * 查询日志字段去重值（observe-data-server /v1/api_server/log/field_values 接口）
     *
     * @param request 字段值查询请求
     * @return observe 统一响应，data 中包含去重后的值列表
     */
    public ObserveBaseResponse<LogFieldValuesData> queryLogFieldValues(LogFieldValuesRequest request) {
        validateFieldValuesRequest(request);
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("end", request.getEnd());
        params.put("field", request.getField());
        params.put("limit", request.getLimit());
        params.put("query", request.getQuery());
        params.put("start", request.getStart());
        String url = buildFormUrl("/v1/api_server/log/field_values", params);
        try {
            URI uri = URI.create(url);
            ResponseEntity<ObserveBaseResponse<LogFieldValuesData>> response = observeRestTemplate.exchange(
                    uri,
                    HttpMethod.GET,
                    null,
                    new ParameterizedTypeReference<ObserveBaseResponse<LogFieldValuesData>>() {});
            return response.getBody();
        } catch (Exception e) {
            log.error("调用 observe-data-server 日志 field_values 接口异常, url={}", url, e);
            throw new RuntimeException("调用底层日志 field_values 服务失败: " + e.getMessage(), e);
        }
    }

    /**
     * 结构化日志查询（调用 observe-data-server /v1/api_server/log/v2/query，流式返回 LogDataResp）
     *
     * @param request 结构化查询请求
     * @return 日志列表
     */
    public List<LogDataResp> queryLogsStructured(LogStructuredQueryRequest request) {
        String url = "/v2/api_server/log/queryLogs";
        List<LogDataResp> results = new ArrayList<>();
        try {
            observeRestTemplate.execute(url, HttpMethod.POST, clientHttpRequest -> {
                clientHttpRequest.getHeaders().setContentType(MediaType.APPLICATION_JSON);
                clientHttpRequest.getHeaders().setAccept(Collections.singletonList(MediaType.parseMediaType("application/stream+json")));
                byte[] bytes = objectMapper.writeValueAsBytes(request);
                clientHttpRequest.getBody().write(bytes);
            }, response -> {
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(response.getBody(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        line = line.trim();
                        if (!line.isEmpty()) {
                            try {
                                LogDataResp logData = objectMapper.readValue(line, LogDataResp.class);
                                if (logData != null) {
                                    results.add(logData);
                                }
                            } catch (Exception e) {
                                log.warn("解析单行日志响应失败: {}", line, e);
                            }
                        }
                    }
                }
                return results;
            });
        } catch (Exception e) {
            log.error("调用 observe-data-server 结构化日志查询接口异常, url={}", url, e);
            throw new RuntimeException("调用底层结构化日志服务失败: " + e.getMessage(), e);
        }
        return results;
    }

    private static void validateFieldValuesRequest(LogFieldValuesRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("字段值查询参数不能为空");
        }
        if (isBlank(request.getQuery())) {
            throw new IllegalArgumentException("query 不能为空");
        }
        if (isBlank(request.getField())) {
            throw new IllegalArgumentException("field 不能为空");
        }
        Integer limit = request.getLimit();
        if (limit == null || limit <= 0) {
            throw new IllegalArgumentException("limit 必须为正数");
        }
        if (limit > MAX_FIELD_VALUES_LIMIT) {
            throw new IllegalArgumentException("limit 不能超过 " + MAX_FIELD_VALUES_LIMIT);
        }
        Long start = request.getStart();
        Long end = request.getEnd();
        if (start == null || end == null || start <= 0 || end <= 0) {
            throw new IllegalArgumentException("start/end 不能为空且必须为正数");
        }
        if (start > end) {
            throw new IllegalArgumentException("start 不能大于 end");
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static String buildFormUrl(String path, Map<String, Object> params) {
        StringBuilder url = new StringBuilder(path);
        boolean first = true;
        for (Map.Entry<String, Object> entry : params.entrySet()) {
            if (entry.getValue() == null) {
                continue;
            }
            url.append(first ? '?' : '&');
            first = false;
            url.append(formEncode(entry.getKey()))
                    .append('=')
                    .append(formEncode(entry.getValue()));
        }
        return url.toString();
    }

    private static String formEncode(Object value) {
        return URLEncoder.encode(String.valueOf(value), StandardCharsets.UTF_8);
    }

}
