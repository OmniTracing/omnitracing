package io.omnitracing.alerthub.exception;

/**
 * Validation error codes surfaced through {@code AssertUtils} -> {@code BusinessException}.
 *
 * <p>Replaces the internal {@code legacy internal BaseExceptionCode}
 * (artifact {@code legacy internal common-base}). Only {@code PARAM_ERROR} was ever used
 * by alerthub, so only it is carried over.
 *
 * <p>Code and message are kept verbatim, including the unformatted {@code {0}}: every caller
 * passes {@code getMessage()} straight into an exception that the API returns to clients,
 * so changing the text (or switching to {@link ErrorCode#INVALID_API_PARAMETER}, whose
 * message differs) would be a user-visible behaviour change.
 */
public enum ValidationErrorCode {

    PARAM_ERROR("10001", "参数校验失败【{0}】"),
    ;

    private final String code;
    private final String message;

    ValidationErrorCode(String code, String message) {
        this.code = code;
        this.message = message;
    }

    public String getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }
}
