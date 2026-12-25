package io.omnitracing.observation.datacollector.dto.req;

import io.omnitracing.observation.datacollector.enums.ConfigStatusEnum;
import lombok.Data;

import java.io.Serializable;

/**
 * @create 2024/11/28 17:25
 */
@Data
public class PaasInstancePageReq extends PageQuery implements Serializable {

    /**
     * group ID
     */
    private Long groupId;

    /**
     * 名称
     */
    private String name;

    /**
     * 实例ID
     */
    private String instanceId;

    /**
     * 区域
     */
    private String region;

    /**
     * IP地址
     */
    private String ip;

    /**
     * 端口
     */
    private Integer port;

    /**
     * 类型，MySQL、Redis
     */
    private String type;

    /**
     * 状态
     *
     * @see ConfigStatusEnum#getCode()
     */
    private String status;

    /**
     * 环境
     */
    private String env;

    /**
     * 团队组
     */
    private String teamGroup;

}
