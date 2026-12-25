package io.omnitracing.alerthub.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.omnitracing.alerthub.exception.ErrorCode;

import java.io.Serializable;

@JsonInclude(JsonInclude.Include.NON_NULL)
public class BaseResponse<T> implements Serializable {
    private String requestId;
    private String code;
    private String message;
    private T data;

    public BaseResponse() {
        this.code = ErrorCode.OK.getCode();
        this.message = ErrorCode.OK.formatMessage();
    }

    public BaseResponse(T data) {
        this.code = ErrorCode.OK.getCode();
        this.message = ErrorCode.OK.formatMessage();
        this.data = data;
    }

    public BaseResponse(ErrorCode code, String message, T data) {
        this.code = code.getCode();
        this.message = message;
        this.data = data;
    }

    public static <T> BaseResponse build() {
        return new BaseResponse();
    }

    public static <T> BaseResponse<T> build(T data) {
        return new BaseResponse<>(data);
    }

    public static <T> BaseResponse<T> build(ErrorCode code, Object... args) {
        return new BaseResponse(code, code.formatMessage(args), null);
    }


    public static <T> BaseResponse<T> build(ErrorCode code, Object[] args, T data) {
        return new BaseResponse(code, code.formatMessage(args), data);
    }

    public String getRequestId() {
        return this.requestId;
    }

    public void setRequestId(String requestId) {
        this.requestId = requestId;
    }

    public boolean isSuccess() {
        return ErrorCode.OK.getCode().equals(this.code);
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public T getData() {
        return data;
    }

    public void setData(T data) {
        this.data = data;
    }
}
