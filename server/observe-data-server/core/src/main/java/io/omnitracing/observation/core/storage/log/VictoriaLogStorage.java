package io.omnitracing.observation.core.storage.log;

import io.omnitracing.observation.core.storage.log.model.Facet;
import io.omnitracing.observation.core.storage.log.model.FieldValueHits;
import io.omnitracing.observation.core.storage.log.model.HitStat;
import io.omnitracing.observation.core.storage.log.model.LogStats;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Collectors;


@Component
public class VictoriaLogStorage implements LogStorage {

    private static final Logger logger = LoggerFactory.getLogger(VictoriaLogStorage.class);

    private final WebClient webClient;

    public VictoriaLogStorage(@Qualifier("logStorageClient") WebClient webClient) {
        this.webClient = webClient;
    }

    private <X> Mono<X> execRemoteMonoQuery(String path, String ql, Class<X> clazz) {
        return webClient.post()
                .uri(uriBuilder ->
                        uriBuilder.path(path).build())
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .accept(MediaType.APPLICATION_JSON)
                .bodyValue(ql)
                .retrieve()
                .bodyToMono(clazz);
    }

    private <X> Flux<X> execRemoteFluxQuery(String path, String ql, Class<X> clazz) {
        return webClient.post()
                .uri(uriBuilder ->
                        uriBuilder.path(path).build())
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .accept(MediaType.APPLICATION_STREAM_JSON)
                .bodyValue(ql)
                .retrieve()
                .bodyToFlux(clazz);
    }

    @Override
    public Mono<HitStat> hitsStatsByField(String ql, String groupField, String step, String start, String end) {
	    Map<String, Object> params = new HashMap<>();
	    params.put("query", ql);
	    params.put("step", step);
	    params.put("start", start);
	    params.put("end", end);
		if (!StringUtils.isEmpty(groupField)) {
			params.put("field", groupField);
		}
	    return execRemoteMonoQuery("/hits", buildUrlEncodedParams(params), HitStat.class);
    }

    /**
     * Field Limit
     */
    @Override
    public Flux<String> doQuery(String ql, int limit, int offset, String start, String end) {
        Map<String, Object> params = new HashMap<>();
        params.put("query", ql);
        params.put("limit", limit);
        params.put("offset", offset);
        params.put("start", start);
        params.put("end", end);
        return execRemoteFluxQuery("/query", buildUrlEncodedParams(params), String.class);
    }

    @Override
    public Flux<String> tail(String ql, int start_offset, int refresh_interval_seconds) {
        Map<String, Object> params = new HashMap<>();
        params.put("query", ql);
        if (start_offset > 0) {
            params.put("start_offset", start_offset + "s");
        }
        if (refresh_interval_seconds > 0) {
            params.put("refresh_interval", Math.max(200, refresh_interval_seconds) + "ms");
        }
        return execRemoteFluxQuery("/tail", buildUrlEncodedParams(params), String.class);
    }

    @Override
    public Mono<Facet> facets(String ql) {
        return execRemoteMonoQuery("/facets", ql, Facet.class);
    }

    @Override
    public Mono<FieldValueHits> streamIds(String ql) {
        return execRemoteMonoQuery("/stream_ids", ql, FieldValueHits.class);
    }

    @Override
    public Mono<FieldValueHits> streams(String ql, String start, String end) {
        Map<String, Object> params = new HashMap<>();
        params.put("query", ql);
        params.put("start", start);
        params.put("end", end);
        return execRemoteMonoQuery("/streams", buildUrlEncodedParams(params), FieldValueHits.class);
    }

    @Override
    public Mono<FieldValueHits> fieldNames(String ql, String start, String end) {
        Map<String, Object> params = new HashMap<>();
        params.put("query", ql);
        params.put("start", start);
        params.put("end", end);
        return execRemoteMonoQuery("/field_names", buildUrlEncodedParams(params), FieldValueHits.class);
    }

    public Mono<FieldValueHits> fieldValues(String ql, String field, int limit, String start, String end) {
        Map<String, Object> params = new HashMap<>();
        params.put("query", ql);
        params.put("field", field);
        params.put("start", start);
        params.put("end", end);
        if (limit > 0) {
            params.put("limit", limit);
        }
        return execRemoteMonoQuery("/field_values", buildUrlEncodedParams(params), FieldValueHits.class);
    }

    @Override
    public Mono<LogStats> statsVector(String ql) {
        Map<String, Object> params = new HashMap<>();
        params.put("query", ql);
        return execRemoteMonoQuery("/stats_query", buildUrlEncodedParams(params), LogStats.class);
    }

    @Override
    public Mono<LogStats> statsRange(String ql) {
        Map<String, Object> params = new HashMap<>();
        params.put("query", ql);
        return execRemoteMonoQuery("/stats_query_range", buildUrlEncodedParams(params), LogStats.class);
    }

    private String buildUrlEncodedParams(Map<String, Object> params) {
        return params.entrySet().stream()
                .map(entry -> {
                    String k = entry.getKey(), v = entry.getValue().toString();
                    try {
                        k = URLEncoder.encode(entry.getKey(), "UTF-8");
                        v = URLEncoder.encode(entry.getValue().toString(), "UTF-8");
                    } catch (UnsupportedEncodingException e) {
                        logger.error("Build log query url-encoded param error", e);
                    }
                    return String.format("%s=%s", k, v);
                })
                .collect(Collectors.joining("&"));
    }

}
