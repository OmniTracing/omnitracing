package io.omnitracing.alerthub.config.exception;

/**
 * @create 2024/3/14 16:49
 * @description 业务异常对象
 */
public class BusinessException extends RuntimeException{

    public BusinessException(String message) {
        super(message);
    }

    public BusinessException() {
    }

    public BusinessException(String message, Throwable cause) {
        super(message, cause);
    }

    public BusinessException(Throwable cause) {
        super(cause);
    }
}
