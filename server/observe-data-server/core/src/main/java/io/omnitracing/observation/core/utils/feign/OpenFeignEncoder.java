package io.omnitracing.observation.core.utils.feign;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.omnitracing.observation.core.common.base.BaseExceptionCode;
import io.omnitracing.observation.core.common.base.BusinessException;
import io.omnitracing.observation.core.common.enums.ErrorCode;
import feign.RequestTemplate;
import feign.Util;
import feign.codec.EncodeException;
import feign.codec.Encoder;
import lombok.extern.slf4j.Slf4j;

import java.lang.reflect.Type;

/**
 * @create 2025/10/17 15:47
 * @description TODO
 */
@Slf4j
public class OpenFeignEncoder implements Encoder {
    private final ObjectMapper mapper;

    public OpenFeignEncoder(ObjectMapper mapper){
        this.mapper = mapper;
    }

    @Override
    public void encode(Object object, Type type, RequestTemplate requestTemplate) throws EncodeException {
        try {
            requestTemplate.body(mapper.writeValueAsBytes(object), Util.UTF_8);
        } catch (JsonProcessingException e) {
            log.error("feign object:[{}] encode error.", object);
            throw new BusinessException(ErrorCode.REMOTE_CALL_ERROR.getCode(), "open feign object encode error" + e.getMessage());
        }
    }
}
