package io.omnitracing.observation.datacollector.dto.req;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serializable;

/**
 * @create 2024/11/28 17:36
 */
@Data
@Accessors(chain = true)
public class PaasAppKeyAddReq implements Serializable {

    /**
     * 业务组ID
     */
    private Long groupId;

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
     * 创建人
     */
    private String createBy;

    /**
     * 腾讯云地址
     */
    private String endpoint;

}
