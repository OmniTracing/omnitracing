package io.omnitracing.observation.datacollector.dto.req;

import lombok.Data;

import java.io.Serializable;

/**
 * @create 2024/11/28 17:15
 */
@Data
public class PaasInstanceUpdateReq implements Serializable {

    /**
     * id
     */
    private Long id;

    /**
     * 团队组
     */
    private String teamGroup;

    /**
     * enabled:启用，disabled:禁用
     */
    private String status;

    /**
     * 应用ID
     */
    private String secretId;

    /**
     * 密钥
     */
    private String secretKey;

    /**
     * 更新人
     */
    private String updateBy;

}
