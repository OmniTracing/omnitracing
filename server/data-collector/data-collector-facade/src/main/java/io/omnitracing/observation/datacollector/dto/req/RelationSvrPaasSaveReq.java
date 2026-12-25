package io.omnitracing.observation.datacollector.dto.req;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serializable;
import java.util.List;

/**
 * @create 2025/2/27 15:54
 */
@Data
@Accessors(chain = true)
public class RelationSvrPaasSaveReq implements Serializable {

    /**
     * 业务组ID
     */
    private Long groupId;

    /**
     * 服务列表
     */
    private List<String> services;

    /**
     * 实例ID
     */
    private String instanceId;

    /**
     * 环境
     */
    private String env;

    /**
     * 创建人
     */
    private String createBy;

}
