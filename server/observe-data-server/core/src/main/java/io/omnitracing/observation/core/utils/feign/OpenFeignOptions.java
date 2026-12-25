package io.omnitracing.observation.core.utils.feign;

import lombok.Data;
import lombok.extern.slf4j.Slf4j;

import static io.omnitracing.observation.core.utils.feign.OpenFeignUtils.DEFAULT_HTTP_CONNECT_TIMEOUT;
import static io.omnitracing.observation.core.utils.feign.OpenFeignUtils.DEFAULT_HTTP_READ_TIMEOUT;
import static io.omnitracing.observation.core.utils.feign.OpenFeignUtils.DEFAULT_HTTP_RETRY_PERIOD;
import static io.omnitracing.observation.core.utils.feign.OpenFeignUtils.DEFAULT_HTTP_RETRY_TIMES;

/**
 * @create 2025/10/17 16:10
 * @description TODO
 */
@Data
@Slf4j
public class OpenFeignOptions {

    public Integer connectTimeout = DEFAULT_HTTP_CONNECT_TIMEOUT;

    public Integer readTimeout = DEFAULT_HTTP_READ_TIMEOUT;

    public Integer retryTimes = DEFAULT_HTTP_RETRY_TIMES;

    public Integer retryPeriod = DEFAULT_HTTP_RETRY_PERIOD;
}
