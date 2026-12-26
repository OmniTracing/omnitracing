package io.omnitracing.observation.ai.service.diagnosis.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.omnitracing.observation.ai.config.DiagnosisAppConfig;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.reactive.function.client.WebClient;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Blocking structured-conclusion client calling {@code davis-agent}
 * ({@code POST /api/v1/workflows/summarize}) to extract {@code SimplificationSummary} JSON.
 *
 * <p>Replaces the external Dify workflow dependency by default
 * ({@code diagnosis.workflow.provider=davis}).</p>
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "diagnosis.workflow.provider", havingValue = "davis", matchIfMissing = true)
public class DavisWorkflowClient implements DiagnosisWorkflowClient {

    static final String SUMMARIZE_PATH = "/api/v1/workflows/summarize";
    private static final String DEFAULT_ENDPOINT = "http://davis-agent:8090";
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final DiagnosisAppConfig config;
    private final WebClient.Builder webClientBuilder;

    @Autowired
    public DavisWorkflowClient(DiagnosisAppConfig config) {
        this(config, WebClient.builder());
    }

    DavisWorkflowClient(DiagnosisAppConfig config, WebClient.Builder webClientBuilder) {
        this.config = config;
        this.webClientBuilder = webClientBuilder;
    }

    @Override
    public String runFullReport(String rawReport) {
        return runFullReport(rawReport, null);
    }

    @Override
    public String runFullReport(String rawReport, String operator) {
        if (!StringUtils.hasText(rawReport)) {
            throw new IllegalArgumentException("rawReport is required");
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("rawReport", rawReport);
        if (StringUtils.hasText(operator)) {
            payload.put("operator", operator.trim());
        } else if (StringUtils.hasText(config.getWorkflowTeamUser())) {
            payload.put("operator", config.getWorkflowTeamUser().trim());
        }

        String responseBody = executePost(payload);
        return parseAndValidateResponse(responseBody);
    }

    private String executePost(Map<String, Object> payload) {
        int timeoutSec = config.getWorkflowTimeout() != null && config.getWorkflowTimeout() > 0
                ? config.getWorkflowTimeout()
                : 120;
        WebClient client = webClientBuilder.baseUrl(resolveEndpoint()).build();
        WebClient.RequestBodySpec spec = client.post()
                .uri(SUMMARIZE_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON);
        if (StringUtils.hasText(config.getWorkflowToken())) {
            spec = spec.header(HttpHeaders.AUTHORIZATION, "Bearer " + config.getWorkflowToken().trim());
        }

        try {
            return spec.bodyValue(payload)
                    .retrieve()
                    .onStatus(s -> !s.is2xxSuccessful(), r -> r.bodyToMono(String.class)
                            .defaultIfEmpty("")
                            .map(b -> new DifyWorkflowException(
                                    "davis summarize http error: status=" + r.statusCode().value(), b)))
                    .bodyToMono(String.class)
                    .timeout(Duration.ofSeconds(timeoutSec))
                    .block();
        } catch (DifyWorkflowException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new DifyWorkflowException("davis summarize call failed: " + ex.getMessage(), ex);
        }
    }

    static String parseAndValidateResponse(String responseBody) {
        if (!StringUtils.hasText(responseBody)) {
            throw new DifyWorkflowException("davis summarize returned empty body");
        }
        try {
            JsonNode root = MAPPER.readTree(responseBody);
            String status = root.path("status").asText("");
            if (!"succeeded".equalsIgnoreCase(status)) {
                throw new DifyWorkflowException("davis summarize status not succeeded: " + status);
            }
            String candidate = extractResultJson(root);
            JsonNode validated = MAPPER.readTree(candidate);
            if (validated == null || !validated.isObject()) {
                throw new DifyWorkflowException("davis summarize result is not a JSON object");
            }
            return MAPPER.writeValueAsString(validated);
        } catch (DifyWorkflowException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new DifyWorkflowException("davis summarize response parse failed", ex);
        }
    }

    private static String extractResultJson(JsonNode root) throws Exception {
        JsonNode resultJsonNode = root.get("resultJson");
        if (resultJsonNode != null && resultJsonNode.isTextual() && StringUtils.hasText(resultJsonNode.asText())) {
            return resultJsonNode.asText();
        }
        JsonNode resultObj = root.get("result");
        if (resultObj != null && resultObj.isObject()) {
            return MAPPER.writeValueAsString(resultObj);
        }
        throw new DifyWorkflowException("davis summarize response missing result");
    }

    private String resolveEndpoint() {
        if (StringUtils.hasText(config.getWorkflowEndpoint())) {
            return config.getWorkflowEndpoint().trim();
        }
        if (StringUtils.hasText(config.getAgentEndpoint())) {
            return config.getAgentEndpoint().trim();
        }
        return DEFAULT_ENDPOINT;
    }
}
