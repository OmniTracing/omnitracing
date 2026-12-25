package io.omnitracing.observation.ai.service.diagnosis.client;

import io.omnitracing.observation.ai.config.DiagnosisAppConfig;
import org.apache.commons.lang3.StringUtils;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.util.StreamUtils;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 本地 Dify Workflow 冒烟测试。
 *
 * <p>仅在显式配置 {@code DIAGNOSIS_WORKFLOW_TOKEN} 环境变量时执行真实网络调用；
 * 未配置时测试会跳过，因此不会在本地或 CI 中误发请求。</p>
 *
 * <p>在 IDEA 中运行本类前，先在 Run Configuration 的 Environment variables 中配置：
 * {@code DIAGNOSIS_WORKFLOW_TOKEN=<Apollo 中的 diagnosis.workflow.token>}。
 * 可选环境变量：{@code DIAGNOSIS_WORKFLOW_ENDPOINT}、
 * {@code DIAGNOSIS_WORKFLOW_TEAM_USER}。</p>
 */
class DifyWorkflowLocalSmokeTest {

    private static final String TOKEN_ENV = "DIAGNOSIS_WORKFLOW_TOKEN";
    private static final String ENDPOINT_ENV = "DIAGNOSIS_WORKFLOW_ENDPOINT";
    private static final String TEAM_USER_ENV = "DIAGNOSIS_WORKFLOW_TEAM_USER";

    private static final String REPORT_RESOURCE = "workflow-smoke-report.txt";
    private static final int MAX_DIAGNOSTIC_RESPONSE_LENGTH = 4096;
    private static final Pattern SENSITIVE_JSON_FIELD = Pattern.compile(
            "(?i)(\"(?:authorization|token|api[_-]?key|rawReport|password)\"\\s*:\\s*\")([^\"]*)(\")");
    private static final String REPORT_PLACEHOLDER = "REPLACE_WITH_REAL_DIAGNOSIS_REPORT";

    @Test
    void invokesWorkflowAndPrintsStructuredConclusion() throws IOException {
        String token = System.getenv(TOKEN_ENV);
        Assumptions.assumeTrue(StringUtils.isNotBlank(token),
                "Set " + TOKEN_ENV + " in the IDEA Run Configuration to invoke the real workflow");
        // 不再内置任何默认端点/用户：手工冒烟必须显式指向自己的工作流服务
        String endpoint = System.getenv(ENDPOINT_ENV);
        Assumptions.assumeTrue(StringUtils.isNotBlank(endpoint),
                "Set " + ENDPOINT_ENV + " to your workflow endpoint to run this smoke test");

        String rawReport = readRawReport();
        Assumptions.assumeTrue(StringUtils.isNotBlank(rawReport),
                REPORT_RESOURCE + " must contain a non-blank diagnosis report");
        Assumptions.assumeFalse(rawReport.contains(REPORT_PLACEHOLDER),
                "Replace the placeholder content in " + REPORT_RESOURCE + " before invoking the real workflow");

        DiagnosisAppConfig config = new DiagnosisAppConfig();
        ReflectionTestUtils.setField(config, "workflowEndpoint",
                endpoint);
        ReflectionTestUtils.setField(config, "workflowToken", token);
        ReflectionTestUtils.setField(config, "workflowTeamUser",
                environmentOrDefault(TEAM_USER_ENV, ""));
        ReflectionTestUtils.setField(config, "workflowTimeout", 300);

        DifyWorkflowClient client = new DifyWorkflowClient(config);
        String result;
        try {
            result = client.runFullReport(rawReport);
        } catch (DifyWorkflowException e) {
            System.err.println("\n=== Dify workflow error (local smoke test only) ===\nstatus: "
                    + e.getMessage() + "\nresponse: " + sanitizeForConsole(e.getResponseBody()));
            throw e;
        }

        System.out.println("\n=== Dify workflow structured conclusion ===\n" + result);
        assertTrue(StringUtils.isNotBlank(result), "workflow must return a non-blank JSON conclusion");
    }

    private String readRawReport() throws IOException {
        ClassPathResource resource = new ClassPathResource(REPORT_RESOURCE);
        try (InputStream inputStream = resource.getInputStream()) {
            return StreamUtils.copyToString(inputStream, StandardCharsets.UTF_8);
        }
    }

    private String environmentOrDefault(String environmentName, String defaultValue) {
        String value = System.getenv(environmentName);
        return StringUtils.isBlank(value) ? defaultValue : value;
    }

    private String sanitizeForConsole(String responseBody) {
        if (StringUtils.isBlank(responseBody)) {
            return "<empty>";
        }
        String limitedResponse = responseBody.length() <= MAX_DIAGNOSTIC_RESPONSE_LENGTH
                ? responseBody
                : responseBody.substring(0, MAX_DIAGNOSTIC_RESPONSE_LENGTH) + "...<truncated>";
        return SENSITIVE_JSON_FIELD.matcher(limitedResponse).replaceAll("$1***$3");
    }
}
