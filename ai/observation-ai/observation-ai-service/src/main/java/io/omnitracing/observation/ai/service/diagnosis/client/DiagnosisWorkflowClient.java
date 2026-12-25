package io.omnitracing.observation.ai.service.diagnosis.client;

/**
 * Dify/Knot 阻塞式工作流客户端,用于调用 {@code /apigw/workflow_api/v1/workflows/run}
 * 获取完整诊断报告。
 *
 * <p>与 {@link DiagnosisAgentClient}/{@link KnotAgentClient} 的 SSE 流式协议完全独立,
 * 采用 blocking 模式同步返回结果。</p>
 *
 * @since M2.2
 */
public interface DiagnosisWorkflowClient {

    /**
     * 以 blocking 模式调用 Dify 工作流,传入原始报告并返回 {@code data.outputs.result}
     * (仅当该值为合法 JSON 时返回)。
     *
     * @param rawReport 原始告警/诊断报告文本
     * @return {@code data.outputs.result} 的合法 JSON 字符串
     * @throws DifyWorkflowException 当 HTTP 非 2xx、超时、工作流状态非 succeeded、
     *                               或返回结果非合法 JSON 时抛出
     */
    String runFullReport(String rawReport);

    /**
     * 以 blocking 模式调用 Dify 工作流,传入原始报告并返回 {@code data.outputs.result}
     * (仅当该值为合法 JSON 时返回)。当 {@code operator} 非空时,将其作为 Dify 请求的
     * {@code X-Username} 头和 {@code user} 字段;为空时回退到配置的 service-user。
     *
     * @param rawReport 原始告警/诊断报告文本
     * @param operator  操作人用户名(为 null/空时使用 service-user)
     * @return {@code data.outputs.result} 的合法 JSON 字符串
     * @throws DifyWorkflowException 当 HTTP 非 2xx、超时、工作流状态非 succeeded、
     *                               或返回结果非合法 JSON 时抛出
     */
    default String runFullReport(String rawReport, String operator) {
        return runFullReport(rawReport);
    }
}
