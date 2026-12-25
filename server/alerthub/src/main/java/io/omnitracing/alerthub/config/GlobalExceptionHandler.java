package io.omnitracing.alerthub.config;

import io.omnitracing.alerthub.exception.BizException;
import io.omnitracing.alerthub.exception.ErrorCode;
import io.omnitracing.alerthub.model.BaseResponse;
import io.omnitracing.alerthub.web.ApiRequestSession;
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
     * @param bizException
     * @return
     */
    @ExceptionHandler(value = BizException.class)
    @ResponseBody
    public BaseResponse<String> bizExceptionHandler(BizException bizException) {
        log.error("biz error is :", bizException);
        BaseResponse<String> errorResponse = new BaseResponse<>();
        errorResponse.setCode(ErrorCode.UNKNOWN_ERROR.getCode());
        errorResponse.setMessage(bizException.getMessage());
        return ApiRequestSession.createResponse(id -> errorResponse);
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
        errorResponse.setCode(ErrorCode.BIZ_ERROR.getCode());
        errorResponse.setMessage(exception.getMessage());
        return ApiRequestSession.createResponse(id -> errorResponse);
    }
}
