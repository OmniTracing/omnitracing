package io.omnitracing.observation.datacollector.dto;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serializable;

/**
 * @create 2025/2/27 20:43
 */
@Data
@Accessors(chain = true)
public class RelationSvrPaasDTO implements Serializable {

    /**
     * 业务组ID
     */
    private Long groupId;

    /**
     * 名称
     */
    private String serviceName;

    /**
     * 实例ID
     */
    private String instanceId;

    /**
     * 环境类型，uat、prod
     */
    private String env;

}
