package io.omnitracing.observation.core.config;

import io.omnitracing.observation.core.common.base.BaseExceptionCode;
import io.omnitracing.observation.core.common.base.BusinessException;
import io.omnitracing.observation.core.common.base.BaseResponse;
import io.omnitracing.observation.core.common.enums.ErrorCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseBody;

/**
 * @create 2025/10/14 16:31
 * @description 全局异常捕获器
 */
@ControllerAdvice
@Slf4j
public class GlobalExceptionConfig {

    @ExceptionHandler(value = BusinessException.class)
    @ResponseBody
    public BaseResponse<String> businessExceptionHandler(BusinessException businessException) {
        log.error("business error :", businessException);
        BaseResponse<String> errorResponse = new BaseResponse<>();
        errorResponse.setCode(businessException.getCode());
        errorResponse.setMessage(businessException.getMessage());
        return errorResponse;
    }

    @ExceptionHandler(value = Exception.class)
    @ResponseBody
    public BaseResponse<String> systemExceptionHandler(Exception exception) {
        log.error("system error is :", exception);
        BaseResponse<String> errorResponse = new BaseResponse<>();
        errorResponse.setCode(BaseExceptionCode.SYSTEM_EXCEPTION.getCode());
        errorResponse.setMessage(exception.getMessage());
        return errorResponse;
    }
}
