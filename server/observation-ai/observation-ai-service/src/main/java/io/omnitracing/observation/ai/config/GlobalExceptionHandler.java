package io.omnitracing.observation.ai.config;

import io.omnitracing.common.base.exception.BaseExceptionCode;
import io.omnitracing.common.base.exception.BusinessException;
import io.omnitracing.common.base.response.BaseResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseBody;

/**
 * @create 2024/3/14 16:44
 * @description 全局异常处理器
 */
@ControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    /**
     * 业务异常捕获
     *
     * @param businessException
     * @return
     */
    @ExceptionHandler(value = BusinessException.class)
    @ResponseBody
    public BaseResponse<String> bizExceptionHandler(BusinessException businessException) {
        log.warn("businessException is :", businessException);
        BaseResponse<String> errorResponse = new BaseResponse<>();
        errorResponse.setCode(businessException.getCode());
        errorResponse.setMessage(businessException.getMessage());
        return errorResponse;
    }

    /**
     * 系统异常捕获
     *
     * @param exception
     * @return
     */
    @ExceptionHandler(value = Exception.class)
    @ResponseBody
    public BaseResponse<String> systemExceptionHandler(Exception exception) {
        log.error("system error is :", exception);
        BaseResponse<String> errorResponse = new BaseResponse<>();
        errorResponse.setCode(BaseExceptionCode.SERVER_BUSY.getCode());
        errorResponse.setMessage(BaseExceptionCode.SERVER_BUSY.getMessage());
        return errorResponse;
    }
}
