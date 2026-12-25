package io.omnitracing.observation.ai.controller;

import io.omnitracing.common.base.response.BaseResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * @create 2025-07-10
 * @description 健康检测
 */
@RestController
public class HealthController {

    @GetMapping("health")
    public BaseResponse<String> health() {
        return BaseResponse.build("success");
    }


}
