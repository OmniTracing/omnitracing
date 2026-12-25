package io.omnitracing.observation.ai.service.diagnosis.client;

import lombok.Getter;

/**
 * Knot HTTP 非 2xx 异常(对齐 Python SDK {@code APIError})。
 *
 * @since M1.6 (Story 135358488 模块 F)
 */
@Getter
public class KnotApiException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    /**
     * HTTP 状态码。
     */
    private final int statusCode;

    /**
     * HTTP status 字符串(如 {@code "200 OK"})。
     */
    private final String status;

    /**
     * 响应体(已截断到 8KB,UTF-8 解码)。
     */
    private final String body;

    public KnotApiException(int statusCode, String status, String body) {
        super("knot api error: " + status + ", body=" + body);
        this.statusCode = statusCode;
        this.status = status;
        this.body = body;
    }
}
