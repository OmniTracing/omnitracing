/*
 * Copyright 2026 The OmniTracing Authors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.omnitracing.alerthub.client.datacollector.dto;

import java.io.Serializable;

/**
 * RPC 统一响应结构体
 *
 * <p>Local copy of {@code io.omnitracing.alerthub.client.datacollector.dto.BaseRpcResponse}, used by alerthub's
 * in-process service layer. {@link #success()} keeps the semantics of the jar the internal
 * project actually resolved to ({@code code.equals("0")}), not the repository source's
 * {@code isSuccess()} ({@code "200" || "0"}).
 */
public class BaseRpcResponse<T> implements Serializable {

    private static final long serialVersionUID = 1L;

    private String code = "0";
    private String message = "success";
    private T data;
    private String traceId;

    public BaseRpcResponse() {
    }

    public BaseRpcResponse(T data) {
        this.data = data;
    }

    public static <T> BaseRpcResponse<T> build() {
        return new BaseRpcResponse<>();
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

    public boolean success() {
        return "0".equals(this.code);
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

    public String getTraceId() {
        return traceId;
    }

    public void setTraceId(String traceId) {
        this.traceId = traceId;
    }

    public void setData(T data) {
        this.data = data;
    }
}
