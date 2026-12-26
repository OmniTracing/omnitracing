package io.omnitracing.observation.ai.service.diagnosis.client;

import io.omnitracing.observation.ai.config.DiagnosisAppConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.ExchangeFunction;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DavisWorkflowClientTest {

    private DiagnosisAppConfig config;

    @BeforeEach
    void setUp() {
        config = new DiagnosisAppConfig();
        ReflectionTestUtils.setField(config, "workflowEndpoint", "http://davis-agent:8090");
        ReflectionTestUtils.setField(config, "workflowTimeout", 10);
    }

    @Test
    void runFullReportReturnsCanonicalJsonWhenSucceeded() {
        String body = "{\"status\":\"succeeded\",\"resultJson\":\"{\\\"confidence\\\":\\\"HIGH\\\",\\\"alertDigest\\\":\\\"HTTP 5xx\\\",\\\"directCause\\\":\\\"DB pool exhausted\\\",\\\"keyEvidence\\\":[\\\"wait=64\\\"],\\\"recommendations\\\":[\\\"scale pool\\\"]}\"}";
        ExchangeFunction fx = req -> {
            assertEquals("/api/v1/workflows/summarize", req.url().getPath());
            return Mono.just(ClientResponse.create(HttpStatus.OK)
                    .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                    .body(body)
                    .build());
        };
        DavisWorkflowClient client = new DavisWorkflowClient(config, WebClient.builder().exchangeFunction(fx));

        String json = client.runFullReport("### 报告正文", "alice");

        assertTrue(json.contains("\"confidence\":\"HIGH\""));
        assertTrue(json.contains("\"directCause\":\"DB pool exhausted\""));
    }

    @Test
    void runFullReportThrowsWhenStatusFailedOrNonObjectJson() {
        assertThrows(DifyWorkflowException.class,
                () -> DavisWorkflowClient.parseAndValidateResponse("{\"status\":\"failed\"}"));
        assertThrows(DifyWorkflowException.class,
                () -> DavisWorkflowClient.parseAndValidateResponse("{\"status\":\"succeeded\",\"resultJson\":\"[]\"}"));
    }
}
