package io.omnitracing.alerthub.web.controller.resp;

import lombok.Data;

/**
 * @create 2024/2/28 16:53
 * @description 服务可用率统计VO
 */
@Data
public class ServiceAvailabilityRatioRespVO {

    //服务名
    private String serviceName;

    //服务可用率
    private String serviceAvailabilityRatio;

    //dubbo接口成功率
    private String dubboApiSuccessRate;

    //http接口成功率
    private String httpApiSuccessRate;
}
