package io.omnitracing.observation.datacollector.dto.req;

import lombok.Data;

import java.io.Serializable;

/**
 * 新增腾讯云实例
 *
 * @create 2024/11/28 17:15
 */
@Data
public class PaasInstanceSaveOrUpdateReq implements Serializable {

    /**
     * 业务组ID
     */
    private Long groupId;

    /**
     * 实例ID
     */
    private String instanceId;

    /**
     * 环境
     */
    private String env;

    /**
     * 团队组
     */
    private String teamGroup;

    /**
     * 类型，CDB、TDSQL、REDIS、ES
     */
    private String type;

    /**
     * enabled:启用，disabled:禁用
     */
    private String status;

    /**
     * 创建人
     */
    private String createBy;

    /**
     * 应用ID
     */
    private String secretId;

    /**
     * 密钥
     */
    private String secretKey;

    /**
     * 可用区
     */
    private String region;

}
