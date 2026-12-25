package io.omnitracing.observation.core.web.controller;

import io.omnitracing.observation.core.common.base.BaseResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * @create 2025/10/23 15:28
 * @description TODO
 */
@RestController
public class HealthController {
    @GetMapping("/v1/api_server/health")
    public BaseResponse<String> success() {
        return new BaseResponse<>("success");
    }
}
