package io.omnitracing.alerthub.common.bo.req;

import lombok.Data;

/**
 * @create 2024/4/17 17:43
 * @description 智能分派匹配请求BO
 */
@Data
public class SmartMatchReqBO {

    private String serviceName;
    private String dubboApi;
    private String httpUrl;

}
