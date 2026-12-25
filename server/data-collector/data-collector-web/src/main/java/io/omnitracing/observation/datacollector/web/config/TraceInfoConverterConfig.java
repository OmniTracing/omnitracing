package io.omnitracing.observation.datacollector.web.config;

import ch.qos.logback.classic.pattern.ClassicConverter;
import ch.qos.logback.classic.spi.ILoggingEvent;
import io.omnitracing.observation.datacollector.web.common.enums.WebRequestContextEnum;
import io.omnitracing.observation.datacollector.web.dto.CommonRequestBO;

import java.util.UUID;

/**
 * @create 2025/3/31 15:31
 */
public class TraceInfoConverterConfig  extends ClassicConverter {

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
        StringBuilder builder = new StringBuilder();
        builder.append(request.getTraceId());
        return builder.toString();
    }
}
