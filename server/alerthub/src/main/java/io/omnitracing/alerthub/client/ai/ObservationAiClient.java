/*
 * Copyright 2026 The OmniTracing Authors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.omnitracing.alerthub.client.ai;

import com.fasterxml.jackson.core.type.TypeReference;
import io.omnitracing.alerthub.client.ai.dto.AnalysisSummaryRespDTO;
import io.omnitracing.alerthub.client.ai.dto.IncidentAnalysisSubmitRespDTO;
import io.omnitracing.alerthub.util.JsonUtils;
import io.omnitracing.alerthub.util.http.HttpFluentUtil;
import lombok.Data;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * HTTP client for observation-ai's service-to-service API
 * ({@code /internal/v1/incident-analysis/**}).
 *
 * <p>Replaces the Dubbo references to {@code IncidentAnalysisFacade} and
 * {@code AnalysisSummaryFacade} (ADR-0002). One method per former facade method, same
 * inputs, same outputs; only the transport changed.
 *
 * <p>Error contract: every failure — transport error, non-2xx, or an envelope whose
 * {@code code} is not {@code "200"} — surfaces as {@link IOException}. That matches how call
 * sites already treated the Dubbo {@code BaseRpcResponse#success()} == false case (they
 * either degrade or wrap and rethrow), so no call site changes its failure behaviour.
 */
@Component
public class ObservationAiClient {

    static final String SUCCESS_CODE = "200";

    @Value("${observation-ai.base-url:http://observation-ai:8080}")
    private String baseUrl;

    @Value("${observation-ai.read-timeout-ms:5000}")
    private int readTimeoutMs;

    /** Was {@code IncidentAnalysisFacade#submit}. */
    public Long submit(String incidentId, String username) throws IOException {
        Map<String, Object> body = new HashMap<>();
        body.put("incidentId", incidentId);
        body.put("username", username);
        IncidentAnalysisSubmitRespDTO resp = call("/internal/v1/incident-analysis/submit", body,
                new TypeReference<Envelope<IncidentAnalysisSubmitRespDTO>>() { });
        return resp == null ? null : resp.getSessionId();
    }

    /** Was {@code AnalysisSummaryFacade#getSummary}. Never null on success. */
    public AnalysisSummaryRespDTO getSummary(String incidentId) throws IOException {
        Map<String, Object> body = Collections.singletonMap("incidentId", incidentId);
        AnalysisSummaryRespDTO resp = call("/internal/v1/incident-analysis/summary", body,
                new TypeReference<Envelope<AnalysisSummaryRespDTO>>() { });
        return resp == null ? new AnalysisSummaryRespDTO() : resp;
    }

    /**
     * Was {@code AnalysisSummaryFacade#getBatchAnalysisSummary}: incidentId → has a
     * completed diagnosis. Never null on success.
     */
    public Map<String, Boolean> getBatchSummary(List<String> incidentIds) throws IOException {
        Map<String, Object> body = Collections.singletonMap("incidentIds", incidentIds);
        BatchResult resp = call("/internal/v1/incident-analysis/summary/batch", body,
                new TypeReference<Envelope<BatchResult>>() { });
        return resp == null || resp.getResult() == null ? Collections.emptyMap() : resp.getResult();
    }

    private <T> T call(String path, Object body, TypeReference<Envelope<T>> type) throws IOException {
        String text = HttpFluentUtil.post(baseUrl + path)
                .readTimeout(readTimeoutMs)
                .bodyJson(JsonUtils.toString(body))
                .asString();
        return unwrap(path, text, type);
    }

    /** Package-private for tests: envelope handling is the part most likely to drift. */
    static <T> T unwrap(String path, String text, TypeReference<Envelope<T>> type) throws IOException {
        Envelope<T> env;
        try {
            env = JsonUtils.toObject(text, type);
        } catch (RuntimeException e) {
            throw new IOException("observation-ai " + path + " returned unparseable body", e);
        }
        if (env == null) {
            throw new IOException("observation-ai " + path + " returned empty body");
        }
        if (!SUCCESS_CODE.equals(env.getCode())) {
            throw new IOException("observation-ai " + path + " failed: code=" + env.getCode()
                    + ", message=" + env.getMessage());
        }
        return env.getData();
    }

    /** observation-ai's {@code BaseResponse}: {@code {code:"200", message, data}}. */
    @Data
    static class Envelope<T> {
        private String code;
        private String message;
        private T data;
    }

    @Data
    static class BatchResult {
        private Map<String, Boolean> result;
    }
}
