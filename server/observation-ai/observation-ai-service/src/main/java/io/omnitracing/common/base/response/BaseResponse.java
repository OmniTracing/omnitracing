package io.omnitracing.common.base.response;

import java.io.Serializable;

/**
 * 通用响应封装
 */
public class BaseResponse<T> implements Serializable {

    private static final long serialVersionUID = 1L;

    private String code;
    private String message;
    private T data;

    public BaseResponse() {
        this.code = "200";
        this.message = "success";
    }

    public BaseResponse(T data) {
        this.code = "200";
        this.message = "success";
        this.data = data;
    }

    public BaseResponse(String code, String message) {
        this.code = code;
        this.message = message;
    }

    public BaseResponse(String code, String message, T data) {
        this.code = code;
        this.message = message;
        this.data = data;
    }

    public static <T> BaseResponse<T> build() {
        return new BaseResponse<>();
    }

    public static <T> BaseResponse<T> build(T data) {
        return new BaseResponse<>(data);
    }

    public static <T> BaseResponse<T> build(String code, String message) {
        return new BaseResponse<>(code, message);
    }

    public static <T> BaseResponse<T> build(String code, String message, T data) {
        return new BaseResponse<>(code, message, data);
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
