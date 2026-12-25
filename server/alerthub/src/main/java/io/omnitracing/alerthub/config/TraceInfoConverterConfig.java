package io.omnitracing.alerthub.config;

import ch.qos.logback.classic.pattern.ClassicConverter;
import ch.qos.logback.classic.spi.ILoggingEvent;
import io.omnitracing.alerthub.common.bo.req.CommonRequestBO;
import io.omnitracing.alerthub.common.enums.WebRequestContextEnum;
import io.omnitracing.alerthub.config.interceptor.WebRequestContext;
import io.omnitracing.alerthub.web.controller.req.UserInfoVO;

import java.util.UUID;

/**
 * @create 2024/1/15 15:13
 * @description
 */
public class TraceInfoConverterConfig extends ClassicConverter {

    @Override
    public String convert(ILoggingEvent iLoggingEvent) {
        CommonRequestBO request = (CommonRequestBO) WebRequestContext.get(WebRequestContextEnum.COMMON_REQUEST);
        if (request == null) {
            request = new CommonRequestBO();
            request.setTraceId(UUID.randomUUID().toString());
            WebRequestContext.set(WebRequestContextEnum.COMMON_REQUEST, request);
        }
        return convertFromRequest(request);
    }

    /**
     * 格式化日志
     *
     * @param request
     * @return
     */
    public String convertFromRequest(CommonRequestBO request) {
        UserInfoVO userInfoVO = request.getUserInfoVO();
        StringBuilder builder = new StringBuilder();
        builder.append(request.getTraceId());
        if (userInfoVO != null) {
            builder.append(", username:").append(userInfoVO.getLoginName());
        }
        return builder.toString();
    }
}
