package io.omnitracing.observation.ai.facade.exception;

/**
 * 告警归一化失败时抛出。
 *
 * <p>主链路捕获此异常后仍会写 {@code alert_record(parse_error_msg + raw_message)},
 * 但不会进入决策与会话创建流程。</p>
 *
 * @since M1.2 (Story 135358488 模块 C)
 */
public class AlertParseException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /** 原始消息(用于落库)。 */
    private final String rawMessage;

    public AlertParseException(String message, String rawMessage) {
        super(message);
        this.rawMessage = rawMessage;
    }

    public AlertParseException(String message, String rawMessage, Throwable cause) {
        super(message, cause);
        this.rawMessage = rawMessage;
    }

    public String getRawMessage() {
        return rawMessage;
    }
}
