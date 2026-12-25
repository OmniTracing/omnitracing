package io.omnitracing.alerthub.model;

import io.omnitracing.alerthub.exception.ErrorCode;
import lombok.Data;

import java.io.Serializable;

/**
 * @create 2024/1/12 17:17
 */
@Data
public class BasePageResponse <T> implements Serializable {
    private String requestId;
    private String code;
    private String message;
    private BasePageData<T> data;

    public BasePageResponse() {
        this.code = ErrorCode.OK.getCode();
        this.message = ErrorCode.OK.formatMessage();
    }

    public BasePageResponse(BasePageData<T> data) {
        this.code = ErrorCode.OK.getCode();
        this.message = ErrorCode.OK.formatMessage();
        this.data = data;
    }

    public BasePageResponse(ErrorCode code, String message, BasePageData<T> data) {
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

    public boolean isSuccess() {
        return ErrorCode.OK.getCode().equals(this.code);
    }

}
