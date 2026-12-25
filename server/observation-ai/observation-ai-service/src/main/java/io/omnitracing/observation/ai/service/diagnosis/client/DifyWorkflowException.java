package io.omnitracing.observation.ai.service.diagnosis.client;

/**
 * Dify 工作流调用异常。消息已脱敏,不包含 API key、原始报告或完整响应体。
 *
 * @since M2.2
 */
public class DifyWorkflowException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /**
     * 网关响应体仅供本地冒烟测试诊断使用；不得写入生产日志或异常消息。
     */
    private final String responseBody;

    public DifyWorkflowException(String message) {
        super(message);
        this.responseBody = null;
    }

    public DifyWorkflowException(String message, Throwable cause) {
        super(message, cause);
        this.responseBody = null;
    }

    DifyWorkflowException(String message, String responseBody) {
        super(message);
        this.responseBody = responseBody;
    }

    String getResponseBody() {
        return responseBody;
    }
}
