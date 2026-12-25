package io.omnitracing.observation.datacollector.dto;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serializable;

/**
 * @create 2025/3/28 14:31
 */
@Data
@Accessors(chain = true)
public class SvrTopologyDTO implements Serializable {


    /**
     * 名称
     */
    private String serviceName;

    /**
     * ip
     */
    private String ip;


    /**
     * 端口
     */
    private Integer port;

    /**
     * 类型
     */
    private String type;

    /**
     * 环境类型，uat、prod
     */
    private String env;
}
