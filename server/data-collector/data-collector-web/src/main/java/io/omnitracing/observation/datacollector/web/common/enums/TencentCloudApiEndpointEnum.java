package io.omnitracing.observation.datacollector.web.common.enums;

import lombok.Getter;

/**
 * 腾讯云域名
 * @create 2025/6/4 20:47
 */
@Getter
public enum TencentCloudApiEndpointEnum {

    /**
     * 内部域名
     */
    INTERNAL("internal.tencentcloudapi.com", "内部域名"),

    /**
     * 公网域名
     */
    PUBLIC("tencentcloudapi.com", "公网域名"),
    ;

    private String code;
    private String name;

    TencentCloudApiEndpointEnum(String code, String name) {
        this.code = code;
        this.name = name;
    }

}
