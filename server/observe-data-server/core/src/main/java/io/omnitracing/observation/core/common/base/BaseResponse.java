package io.omnitracing.observation.core.common.base;

import lombok.Data;

import java.io.Serializable;

@Data
public class BaseResponse<T> implements Serializable {

    private static final long serialVersionUID = 1L;

    private String code;
    private String message;
    private T data;

    public BaseResponse() {
        this.code = BaseExceptionCode.SUCCESS.getCode();
        this.message = BaseExceptionCode.SUCCESS.getMessage();
    }

    public BaseResponse(T data) {
        this.code = BaseExceptionCode.SUCCESS.getCode();
        this.message = BaseExceptionCode.SUCCESS.getMessage();
        this.data = data;
    }

    public BaseResponse(String code, String message) {
        this.code = code;
        this.message = message;
    }

    public static <T> BaseResponse<T> build(T data) {
        return new BaseResponse<>(data);
    }

    public static <T> BaseResponse<T> build(String code, String message) {
        return new BaseResponse<>(code, message);
    }
}
