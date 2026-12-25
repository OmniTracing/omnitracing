package io.omnitracing.observation.observequeryservice.exception;

import lombok.Getter;

/**
 * 业务异常类，用于封装业务层的错误信息
 * 抛出此异常后，全局异常处理器会返回友好的错误响应（HTTP 200 + 业务错误码）
 */
@Getter
public class ServiceException extends RuntimeException {

    private final int code;

    public ServiceException(int code, String message) {
        super(message);
        this.code = code;
    }

    public ServiceException(String message) {
        super(message);
        this.code = 500;
    }
}
