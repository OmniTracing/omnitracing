package io.omnitracing.observation.core.utils.feign;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import feign.Feign;
import feign.Request;
import feign.Retryer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;

import static java.util.concurrent.TimeUnit.SECONDS;

/**
 * @create 2025/10/17 15:27
 * @description TODO
 */
@Component
@Slf4j
public class OpenFeignUtils {

    private static volatile ObjectMapper objectMapper;

    public static Integer DEFAULT_HTTP_CONNECT_TIMEOUT = 5000;

    public static Integer DEFAULT_HTTP_READ_TIMEOUT = 5000;

    public static Integer DEFAULT_HTTP_RETRY_TIMES = 2;

    public static Integer DEFAULT_HTTP_RETRY_PERIOD = 100;

    public static <T,R extends DecoderResponse> T createRemoteService(Class<T> clazz, String host, Class<R> responseType) {
        return createRemoteService(clazz, new OpenFeignOptions(), host, responseType);
    }

    public static <T,R extends DecoderResponse> T createRemoteService(Class<T> clazz, OpenFeignOptions options, String host, Class<R> responseType) {
        ObjectMapper mapper = objectMapper();
        OpenFeignEncoder openFeignEncoder = new OpenFeignEncoder(mapper);
        OpenFeignDecoder<R> openApiFeignDecoder = new OpenFeignDecoder<>(mapper, responseType);
        return Feign.builder()
                .encoder(openFeignEncoder)
                .decoder(openApiFeignDecoder)
                .options(new Request.Options(options.getConnectTimeout(), TimeUnit.MILLISECONDS, options.getReadTimeout(), TimeUnit.MILLISECONDS, true))
                .retryer(new Retryer.Default(options.getRetryPeriod(), SECONDS.toMillis(1), options.getRetryTimes()))
                .target(clazz, host);
    }

    public static ObjectMapper objectMapper() {
        if (objectMapper == null) {
            synchronized (OpenFeignUtils.class) {
                if (objectMapper == null) {
                    objectMapper = new ObjectMapper()
                            .setSerializationInclusion(JsonInclude.Include.NON_NULL)
                            .configure(SerializationFeature.INDENT_OUTPUT, true)
                            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
                }
            }
        }
        return objectMapper;
    }
}
