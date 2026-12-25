package io.omnitracing.observation.core.utils.feign;

/**
 * @create 2025/10/17 17:28
 * @description 通用response解析器
 */

public interface DecoderResponse {

    public boolean isSuccess();

    public Object getData();

    public String getMessage();
}
