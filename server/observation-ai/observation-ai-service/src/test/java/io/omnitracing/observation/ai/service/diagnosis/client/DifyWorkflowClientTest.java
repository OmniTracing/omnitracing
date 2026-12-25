package io.omnitracing.observation.ai.service.diagnosis.client;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import io.omnitracing.observation.ai.config.DiagnosisAppConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Answers;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpHeaders;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.util.Map;
import java.util.concurrent.TimeoutException;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link DifyWorkflowClient} 阻塞式工作流客户端聚焦测试。
 *
 * <p>TDD:先写测试(RED),再实现(GREEN)。所有 HTTP 层通过 mock WebClient 替换,
 * 不发起任何真实网络请求。</p>
 *
 * @since M2.2
 */
class DifyWorkflowClientTest {

    private static final String ENDPOINT = "https://workflow.example.invalid/apigw/workflow_api/v1";
    private static final String EXPECTED_URI =
            ENDPOINT + DifyWorkflowClient.WORKFLOW_PATH;
    private static final String RAW_REPORT = "{\"alert\":\"cpu 100%\"}";

    private DiagnosisAppConfig config;
    private DifyWorkflowClient client;
    private WebClient.RequestBodyUriSpec requestSpec;
    private WebClient.ResponseSpec responseSpec;

    @BeforeEach
    void setUp() {
        config = mock(DiagnosisAppConfig.class);
        when(config.getWorkflowEndpoint()).thenReturn(ENDPOINT);
        when(config.getWorkflowToken()).thenReturn("test-workflow-token");
        when(config.getWorkflowTeamUser()).thenReturn("team_tmedev_ops");
        when(config.getWorkflowTimeout()).thenReturn(5);

        client = new DifyWorkflowClient(config);

        WebClient webClient = mock(WebClient.class);
        requestSpec = mock(WebClient.RequestBodyUriSpec.class, Answers.RETURNS_SELF);
        responseSpec = mock(WebClient.ResponseSpec.class, Answers.RETURNS_SELF);
        when(webClient.post()).thenReturn(requestSpec);
        when(requestSpec.retrieve()).thenReturn(responseSpec);

        ReflectionTestUtils.setField(client, "webClient", webClient);
    }

    @Test
    void runFullReport_succeeded_returnsResultAndSendsCorrectRequest() throws Exception {
        String resultJson = "{\"summary\":\"all good\"}";
        when(responseSpec.bodyToMono(String.class))
                .thenReturn(Mono.just(workflowResponse("succeeded", resultJson)));

        String result = client.runFullReport(RAW_REPORT);

        assertEquals(resultJson, result);

        verify(requestSpec).uri(EXPECTED_URI);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Consumer<HttpHeaders>> headersCaptor =
                ArgumentCaptor.forClass(Consumer.class);
        verify(requestSpec).headers(headersCaptor.capture());
        HttpHeaders capturedHeaders = new HttpHeaders();
        headersCaptor.getValue().accept(capturedHeaders);
        assertEquals("Bearer test-workflow-token", capturedHeaders.getFirst("Authorization"));
        assertEquals("team_tmedev_ops", capturedHeaders.getFirst("X-Username"));

        ArgumentCaptor<Object> bodyCaptor = ArgumentCaptor.forClass(Object.class);
        verify(requestSpec).bodyValue(bodyCaptor.capture());
        @SuppressWarnings("unchecked")
        Map<String, Object> body = (Map<String, Object>) bodyCaptor.getValue();
        @SuppressWarnings("unchecked")
        Map<String, Object> inputs = (Map<String, Object>) body.get("inputs");
        assertEquals("fullReport", inputs.get("analysisType"));
        assertEquals(RAW_REPORT, inputs.get("rawReport"));
        assertEquals("blocking", body.get("response_mode"));
        assertEquals("team_tmedev_ops", body.get("user"));

        verify(responseSpec).onStatus(any(), any());
    }

    @Test
    void runFullReport_withOperator_usesOperatorOnlyInUsernameHeader() throws Exception {
        String resultJson = "{\"summary\":\"all good\"}";
        when(responseSpec.bodyToMono(String.class))
                .thenReturn(Mono.just(workflowResponse("succeeded", resultJson)));

        String result = client.runFullReport(RAW_REPORT, "manual-operator");

        assertEquals(resultJson, result);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Consumer<HttpHeaders>> headersCaptor =
                ArgumentCaptor.forClass(Consumer.class);
        verify(requestSpec).headers(headersCaptor.capture());
        HttpHeaders capturedHeaders = new HttpHeaders();
        headersCaptor.getValue().accept(capturedHeaders);
        assertEquals("Bearer test-workflow-token", capturedHeaders.getFirst("Authorization"));
        assertEquals("manual-operator", capturedHeaders.getFirst("X-Username"));

        ArgumentCaptor<Object> bodyCaptor = ArgumentCaptor.forClass(Object.class);
        verify(requestSpec).bodyValue(bodyCaptor.capture());
        @SuppressWarnings("unchecked")
        Map<String, Object> body = (Map<String, Object>) bodyCaptor.getValue();
        assertEquals("team_tmedev_ops", body.get("user"));
    }

    @Test
    void runFullReport_withNullOperator_fallsBackToTeamUser() throws Exception {
        String resultJson = "{\"summary\":\"all good\"}";
        when(responseSpec.bodyToMono(String.class))
                .thenReturn(Mono.just(workflowResponse("succeeded", resultJson)));

        client.runFullReport(RAW_REPORT, null);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Consumer<HttpHeaders>> headersCaptor =
                ArgumentCaptor.forClass(Consumer.class);
        verify(requestSpec).headers(headersCaptor.capture());
        HttpHeaders capturedHeaders = new HttpHeaders();
        headersCaptor.getValue().accept(capturedHeaders);
        assertEquals("team_tmedev_ops", capturedHeaders.getFirst("X-Username"));

        ArgumentCaptor<Object> bodyCaptor = ArgumentCaptor.forClass(Object.class);
        verify(requestSpec).bodyValue(bodyCaptor.capture());
        @SuppressWarnings("unchecked")
        Map<String, Object> body = (Map<String, Object>) bodyCaptor.getValue();
        assertEquals("team_tmedev_ops", body.get("user"));
    }

    @Test
    void runFullReport_nonSucceededStatus_throwsException() {
        when(responseSpec.bodyToMono(String.class))
                .thenReturn(Mono.just(workflowResponse("failed", null)));

        DifyWorkflowException ex = assertThrows(DifyWorkflowException.class,
                () -> client.runFullReport(RAW_REPORT));
        assertTrue(ex.getMessage().contains("not succeeded"));
        assertFalse(ex.getMessage().contains(RAW_REPORT));
        assertFalse(ex.getMessage().contains("test-workflow-token"));
    }

    @Test
    void runFullReport_missingOutputs_throwsException() {
        when(responseSpec.bodyToMono(String.class))
                .thenReturn(Mono.just(workflowResponse("succeeded", null)));

        DifyWorkflowException ex = assertThrows(DifyWorkflowException.class,
                () -> client.runFullReport(RAW_REPORT));
        assertTrue(ex.getMessage().contains("outputs"));
    }

    @Test
    void runFullReport_missingResult_throwsException() {
        when(responseSpec.bodyToMono(String.class))
                .thenReturn(Mono.just("{\"data\":{\"status\":\"succeeded\",\"outputs\":{}}}"));

        DifyWorkflowException ex = assertThrows(DifyWorkflowException.class,
                () -> client.runFullReport(RAW_REPORT));
        assertTrue(ex.getMessage().contains("result"));
    }

    @Test
    void runFullReport_resultNotValidJson_throwsException() {
        when(responseSpec.bodyToMono(String.class))
                .thenReturn(Mono.just(workflowResponse("succeeded", "plain text not json")));

        DifyWorkflowException ex = assertThrows(DifyWorkflowException.class,
                () -> client.runFullReport(RAW_REPORT));
        assertTrue(ex.getMessage().contains("not valid json"));
    }

    @Test
    void runFullReport_resultJsonNull_throwsException() {
        when(responseSpec.bodyToMono(String.class))
                .thenReturn(Mono.just(workflowResponse("succeeded", "null")));

        DifyWorkflowException ex = assertThrows(DifyWorkflowException.class,
                () -> client.runFullReport(RAW_REPORT));
        assertTrue(ex.getMessage().contains("must be a json object"));
    }

    @Test
    void runFullReport_resultIsJsonSchemaDefinition_throwsExceptionForKafkaRetry() {
        String schemaDefinition = "{\"type\":\"object\","
                + "\"properties\":{\"schemaVersion\":{\"type\":\"object\"}},"
                + "\"required\":[\"type\",\"properties\"],"
                + "\"additionalProperties\":false}";
        when(responseSpec.bodyToMono(String.class))
                .thenReturn(Mono.just(workflowResponseWithObjectResult("succeeded", schemaDefinition)));

        DifyWorkflowException ex = assertThrows(DifyWorkflowException.class,
                () -> client.runFullReport(RAW_REPORT));

        assertTrue(ex.getMessage().contains("schema definition"));
    }

    @Test
    void runFullReport_resultEmptyObject_throwsExceptionForKafkaRetry() {
        when(responseSpec.bodyToMono(String.class))
                .thenReturn(Mono.just(workflowResponse("succeeded", "{}")));

        DifyWorkflowException ex = assertThrows(DifyWorkflowException.class,
                () -> client.runFullReport(RAW_REPORT));

        assertTrue(ex.getMessage().contains("empty object"));
    }

    @Test
    void runFullReport_invalidJsonBody_throwsException() {
        when(responseSpec.bodyToMono(String.class))
                .thenReturn(Mono.just("not json at all"));

        DifyWorkflowException ex = assertThrows(DifyWorkflowException.class,
                () -> client.runFullReport(RAW_REPORT));
        assertTrue(ex.getMessage().contains("not valid json"));
    }

    @Test
    void runFullReport_timeout_throwsException() {
        when(responseSpec.bodyToMono(String.class))
                .thenReturn(Mono.error(new TimeoutException()));

        DifyWorkflowException ex = assertThrows(DifyWorkflowException.class,
                () -> client.runFullReport(RAW_REPORT));
        assertTrue(ex.getMessage().contains("timed out"));
        assertFalse(ex.getMessage().contains(RAW_REPORT));
    }

    @Test
    void runFullReport_httpError_throwsSanitizedException() {
        when(responseSpec.bodyToMono(String.class))
                .thenReturn(Mono.error(
                        new DifyWorkflowException("workflow http error: status=500")));

        DifyWorkflowException ex = assertThrows(DifyWorkflowException.class,
                () -> client.runFullReport(RAW_REPORT));
        assertTrue(ex.getMessage().contains("status=500"));
        assertFalse(ex.getMessage().contains(RAW_REPORT));
        assertFalse(ex.getMessage().contains("test-workflow-token"));
    }

    private String workflowResponse(String status, String resultJson) {
        try {
            ObjectMapper mapper = new ObjectMapper();
            ObjectNode root = mapper.createObjectNode();
            ObjectNode data = mapper.createObjectNode();
            data.put("status", status);
            if (resultJson != null) {
                ObjectNode outputs = mapper.createObjectNode();
                outputs.put("result", resultJson);
                data.set("outputs", outputs);
            }
            root.set("data", data);
            return mapper.writeValueAsString(root);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private String workflowResponseWithObjectResult(String status, String resultJson) {
        try {
            ObjectMapper mapper = new ObjectMapper();
            ObjectNode root = mapper.createObjectNode();
            ObjectNode data = mapper.createObjectNode();
            ObjectNode outputs = mapper.createObjectNode();
            data.put("status", status);
            outputs.set("result", mapper.readTree(resultJson));
            data.set("outputs", outputs);
            root.set("data", data);
            return mapper.writeValueAsString(root);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}
