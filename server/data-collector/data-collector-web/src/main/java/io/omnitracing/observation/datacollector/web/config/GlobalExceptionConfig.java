package io.omnitracing.observation.datacollector.web.config;

import io.omnitracing.common.base.response.BaseResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseBody;

/**
 * 全局异常处理
 * @create 2026/8/13 10:52
 */
@ControllerAdvice
@Slf4j
public class GlobalExceptionConfig {

    private static final String bizExceptionCode = "500";

    /**
     *  业务异常捕获
     *
     * @param bizException
     * @return
     */
    @ExceptionHandler(value = io.omnitracing.common.base.exception.BusinessException.class)
    @ResponseBody
    public BaseResponse<String> bizExceptionHandler(io.omnitracing.common.base.exception.BusinessException bizException) {
        log.warn("biz error :", bizException);
        BaseResponse<String> errorResponse = new BaseResponse<>();
        errorResponse.setCode(bizException.getCode());
        errorResponse.setMessage(bizException.getMessage());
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
        errorResponse.setCode("500");
        errorResponse.setMessage(exception.getMessage());
        return errorResponse;
    }
}
