package io.omnitracing.observation.core.remote.response;

import io.omnitracing.observation.core.utils.feign.DecoderResponse;
import lombok.Data;

/**
 * @create 2025/10/17 18:08
 * @description TODO
 */
@Data
public class PrometheusResponse<T> implements DecoderResponse {
    private String status;

    private String error;

    private T data;


    @Override
    public boolean isSuccess() {
        return "success".equals(status);
    }

    @Override
    public Object getData() {
        return data;
    }

    @Override
    public String getMessage() {
        return error;
    }
}
