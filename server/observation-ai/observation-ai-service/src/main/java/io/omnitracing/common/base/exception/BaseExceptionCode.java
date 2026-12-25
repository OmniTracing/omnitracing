package io.omnitracing.common.base.exception;

/**
 * 基础异常错误码
 */
public enum BaseExceptionCode {
    OK("200", "成功"),
    SERVER_BUSY("500", "系统繁忙，请稍后再试"),
    PARAM_ERROR("400", "参数错误"),
    UNAUTHORIZED("401", "未授权"),
    FORBIDDEN("403", "无权限");

    private final String code;
    private final String message;

    BaseExceptionCode(String code, String message) {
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
