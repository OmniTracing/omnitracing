package io.omnitracing.observation.core.utils.feign;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.omnitracing.observation.core.common.base.BusinessException;
import io.omnitracing.observation.core.common.enums.ErrorCode;
import io.omnitracing.observation.core.utils.JsonUtils;
import feign.Response;
import feign.codec.Decoder;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;

/**
 * @create 2025/10/17 15:51
 * @description TODO
 */
@Slf4j
public class OpenFeignDecoder<R extends DecoderResponse> implements Decoder {
    private final ObjectMapper mapper;

    private final Class<R> responseType;

    public OpenFeignDecoder(ObjectMapper mapper, Class<R> responseType) {
        this.mapper = mapper;
        this.responseType = responseType;
    }

    @SuppressWarnings("rawtypes")
    @Override
    public Object decode(Response response, Type type) throws IOException {
        DecoderResponse res = mapper.readValue(response.body().asReader(StandardCharsets.UTF_8), responseType);

        if (res == null) {
            log.error("feign remote call openapi server error:{}.", JsonUtils.toString(res, true));
            throw new BusinessException(ErrorCode.REMOTE_CALL_ERROR.getCode(),  "open feign object encode error");
        }

        if (!res.isSuccess()){
            log.error("feign remote call no success error:{}.", res.getMessage());
            throw new BusinessException(ErrorCode.REMOTE_CALL_ERROR.getCode(), res.getMessage());
        }

        return mapper.readValue(mapper.writeValueAsBytes(res.getData()), mapper.constructType(type));
    }

}
