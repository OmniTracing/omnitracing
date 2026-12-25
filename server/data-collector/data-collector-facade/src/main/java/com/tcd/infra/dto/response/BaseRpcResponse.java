package com.tcd.infra.dto.response;

import java.io.Serializable;

/**
 * RPC 统一响应结构体
 */
public class BaseRpcResponse<T> implements Serializable {

    private static final long serialVersionUID = 1L;

    private String code;
    private String message;
    private T data;

    public BaseRpcResponse() {
        this.code = "200";
        this.message = "success";
    }

    public BaseRpcResponse(T data) {
        this.code = "200";
        this.message = "success";
        this.data = data;
    }

    public BaseRpcResponse(String code, String message) {
        this.code = code;
        this.message = message;
    }

    public BaseRpcResponse(String code, String message, T data) {
        this.code = code;
        this.message = message;
        this.data = data;
    }

    public static <T> BaseRpcResponse<T> build(T data) {
        return new BaseRpcResponse<>(data);
    }

    public static <T> BaseRpcResponse<T> success(T data) {
        return new BaseRpcResponse<>(data);
    }

    public static <T> BaseRpcResponse<T> fail(String code, String message) {
        return new BaseRpcResponse<>(code, message);
    }

    public boolean isSuccess() {
        return "200".equals(this.code) || "0".equals(this.code);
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
