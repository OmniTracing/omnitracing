package io.omnitracing.observation.ai.service.diagnosis.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.omnitracing.observation.ai.config.DiagnosisAppConfig;
import io.netty.resolver.DefaultAddressResolverGroup;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.netty.http.client.HttpClient;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeoutException;

/**
 * Dify/Knot 阻塞式工作流客户端实现。
 *
 * <p>POST {@code {diagnosis.workflow.endpoint}/workflows/run},
 * 请求体 {@code {"inputs":{"analysisType":"fullReport","rawReport":"..."},
 * "response_mode":"blocking","user":"<team-user>"}}。
 * 校验 {@code data.status == "succeeded"} 后返回 {@code data.outputs.result}(仅当合法 JSON)。</p>
 *
 * <p>与 {@link KnotAgentClient} 的 SSE 协议完全独立,不复用其 WebClient 实例或鉴权头。
 * 错误消息已脱敏:不包含 API key、原始报告或完整响应体。</p>
 *
 * @since M2.2
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "diagnosis.workflow.provider", havingValue = "dify")
public class DifyWorkflowClient implements DiagnosisWorkflowClient {

    /** Dify 工作流执行路径(挂载在 {@code diagnosis.workflow.endpoint} 之下)。 */
    static final String WORKFLOW_PATH = "/workflows/run";

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final DiagnosisAppConfig config;
    private final WebClient webClient;

    public DifyWorkflowClient(DiagnosisAppConfig config) {
        this.config = config;
        HttpClient httpClient = HttpClient.create()
                .resolver(DefaultAddressResolverGroup.INSTANCE);
        this.webClient = WebClient.builder()
                .clientConnector(new ReactorClientHttpConnector(httpClient))
                .build();
    }

    @Override
    public String runFullReport(String rawReport) {
        return runFullReport(rawReport, null);
    }

    @Override
    public String runFullReport(String rawReport, String operator) {
        if (rawReport == null || rawReport.isEmpty()) {
            throw new IllegalArgumentException("rawReport is required");
        }
        requireConfig();

        String username = resolveUsername(operator);
        String workflowUser = config.getWorkflowTeamUser();
        Map<String, Object> requestBody = buildRequestBody(rawReport, workflowUser);

        String responseBody;
        try {
            responseBody = webClient.post()
                    .uri(buildUri())
                    .headers(h -> applyHeaders(h, username))
                    .accept(MediaType.APPLICATION_JSON)
                    .bodyValue(requestBody)
                    .retrieve()
                    .onStatus(s -> !s.is2xxSuccessful(), r -> {
                        int code = r.statusCode().value();
                        return r.bodyToMono(String.class)
                                .defaultIfEmpty("")
                                .map(b -> (Throwable) new DifyWorkflowException(
                                        "workflow http error: status=" + code, b));
                    })
                    .bodyToMono(String.class)
                    .timeout(Duration.ofSeconds(config.getWorkflowTimeout()))
                    .block();
        } catch (DifyWorkflowException e) {
            throw e;
        } catch (Exception e) {
            Throwable cause = e.getCause() != null ? e.getCause() : e;
            if (cause instanceof DifyWorkflowException) {
                throw (DifyWorkflowException) cause;
            }
            if (cause instanceof TimeoutException) {
                throw new DifyWorkflowException(
                        "workflow request timed out after " + config.getWorkflowTimeout() + "s");
            }
            throw new DifyWorkflowException(
                    "workflow request failed: " + cause.getClass().getSimpleName());
        }

        String result = parseResult(responseBody);
        log.info("[workflow-client] workflow succeeded");
        return result;
    }

    /**
     * 校验响应体并提取 {@code data.outputs.result}(仅当合法 JSON 时返回)。
     *
     * <p>包可见,便于聚焦测试直接验证解析逻辑。</p>
     *
     * @param body 工作流返回的响应体
     * @return {@code data.outputs.result} 的合法 JSON 字符串
     * @throws DifyWorkflowException 当响应体非法、状态非 succeeded 或结果非合法 JSON 时
     */
    String parseResult(String body) {
        if (body == null || body.isEmpty()) {
            throw new DifyWorkflowException("workflow response body is empty");
        }
        JsonNode root;
        try {
            root = MAPPER.readTree(body);
        } catch (Exception e) {
            throw new DifyWorkflowException("workflow response is not valid json");
        }
        JsonNode data = root.get("data");
        if (data == null || data.isNull() || !data.isObject()) {
            throw new DifyWorkflowException("workflow response missing 'data' field");
        }
        JsonNode statusNode = data.get("status");
        if (statusNode == null || statusNode.isNull() || !statusNode.isTextual()) {
            throw new DifyWorkflowException("workflow response missing 'data.status'");
        }
        String status = statusNode.asText();
        if (!"succeeded".equals(status)) {
            throw new DifyWorkflowException("workflow status not succeeded: " + status);
        }
        JsonNode outputs = data.get("outputs");
        if (outputs == null || outputs.isNull() || !outputs.isObject()) {
            throw new DifyWorkflowException("workflow response missing 'data.outputs'");
        }
        JsonNode resultNode = outputs.get("result");
        if (resultNode == null || resultNode.isNull()) {
            throw new DifyWorkflowException("workflow response missing 'data.outputs.result'");
        }
        String result;
        if (resultNode.isTextual()) {
            result = resultNode.asText();
        } else {
            result = resultNode.toString();
        }
        if (result.isEmpty()) {
            throw new DifyWorkflowException("workflow result is empty");
        }
        JsonNode parsedResult;
        try {
            parsedResult = MAPPER.readTree(result);
        } catch (Exception e) {
            throw new DifyWorkflowException("workflow result is not valid json");
        }
        if (parsedResult == null || !parsedResult.isObject()) {
            throw new DifyWorkflowException("workflow result must be a json object");
        }
        if (parsedResult.size() == 0) {
            throw new DifyWorkflowException("workflow result is an empty object");
        }
        if (isJsonSchemaDefinition(parsedResult)) {
            throw new DifyWorkflowException("workflow result is a schema definition, not actual data");
        }
        return result;
    }

    /** Dify 偶发返回输出字段的 JSON Schema，而不是按该 Schema 生成的实例数据。 */
    private boolean isJsonSchemaDefinition(JsonNode result) {
        JsonNode type = result.get("type");
        JsonNode properties = result.get("properties");
        return type != null
                && type.isTextual()
                && "object".equals(type.asText())
                && properties != null
                && properties.isObject()
                && (result.has("required") || result.has("additionalProperties"));
    }

    private void requireConfig() {
        if (config.getWorkflowEndpoint() == null || config.getWorkflowEndpoint().isEmpty()) {
            throw new DifyWorkflowException("diagnosis.workflow.endpoint not configured");
        }
        if (config.getWorkflowToken() == null || config.getWorkflowToken().isEmpty()) {
            throw new DifyWorkflowException("diagnosis.workflow.token not configured");
        }
        if (config.getWorkflowTeamUser() == null || config.getWorkflowTeamUser().isEmpty()) {
            throw new DifyWorkflowException("diagnosis.workflow.team-user not configured");
        }
    }

    private String resolveUsername(String operator) {
        if (operator == null || operator.isEmpty()) {
            return config.getWorkflowTeamUser();
        }
        return operator;
    }

    private String buildUri() {
        return config.getWorkflowEndpoint() + WORKFLOW_PATH;
    }

    private void applyHeaders(HttpHeaders h, String user) {
        h.set("Authorization", "Bearer " + config.getWorkflowToken());
        h.set("X-Username", user);
    }

    private Map<String, Object> buildRequestBody(String rawReport, String user) {
        Map<String, Object> inputs = new HashMap<>();
        inputs.put("analysisType", "fullReport");
        inputs.put("rawReport", rawReport);

        Map<String, Object> body = new HashMap<>();
        body.put("inputs", inputs);
        body.put("response_mode", "blocking");
        body.put("user", user);
        return body;
    }
}
