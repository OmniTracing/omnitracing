package io.omnitracing.observation.datacollector.dto.req;

import lombok.Data;

import java.io.Serializable;

/**
 * @create 2024/11/28 17:40
 */
@Data
public class PaasAppKeyPageReq extends PageQuery implements Serializable {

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
     * enabled:启用，disabled:禁用
     */
    private String status;


}
