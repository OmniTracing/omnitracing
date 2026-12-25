package io.omnitracing.observation.datacollector.web.controller;

import io.omnitracing.common.base.response.BaseResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 健康检查接口
 *
 * @create 2024/11/29 17:09
 */
@RestController
public class HealthController {

    /**
     * 检查检查
     * @return
     */
    @GetMapping("/health")
    public BaseResponse<Boolean> health() {
        return new BaseResponse<>(true);
    }
}
