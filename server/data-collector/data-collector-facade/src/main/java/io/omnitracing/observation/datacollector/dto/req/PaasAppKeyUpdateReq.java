package io.omnitracing.observation.datacollector.dto.req;

import lombok.Data;

import java.io.Serializable;

/**
 * @create 2024/11/28 17:37
 */
@Data
public class PaasAppKeyUpdateReq implements Serializable {

    /**
     * id
     */
    private Long id;

    /**
     * 名称
     */
    private String name;

    /**
     * 应用ID
     */
    private String secretId;

    /**
     * 密钥
     */
    private String secretKey;

    /**
     * enabled:启用，disabled:禁用
     */
    private String status;

    /**
     * 更新人
     */
    private String updateBy;

    /**
     * 腾讯云请求地址
     * 内网域名：internal.tencentcloudapi.com
     * 外网域名：tencentcloudapi.com
     */
    private String endpoint;


}
