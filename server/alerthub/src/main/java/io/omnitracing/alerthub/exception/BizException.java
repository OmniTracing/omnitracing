package io.omnitracing.alerthub.exception;

public class BizException extends Exception {
    private int statusCode;
    private String errorCode;

    public int getStatusCode() {
        return statusCode;
    }

    public String getErrorCode() {
        return errorCode;
    }

    public BizException(int statusCode, String errorCode, String message) {
        super(String.format("<%s>: %s", errorCode, message));
        this.statusCode = statusCode;
        this.errorCode = errorCode;
    }

    public BizException(ErrorCode errorCode, Object... args) {
        super(errorCode.formatMessage(args));
        this.statusCode = errorCode.getStatusCode();
        this.errorCode = errorCode.getCode();
    }

    public BizException(Exception ex) {
        super("InternalError:" + ex.getMessage(), ex);
        this.statusCode = ErrorCode.SERVER_INTERNAL_ERROR.getStatusCode();
        this.errorCode = ErrorCode.SERVER_INTERNAL_ERROR.getCode();
    }

    @Override
    public String toString() {
        return "BizException <" + errorCode + "> " + this.getMessage();
    }
}
