package io.omnitracing.observation.datacollector.dto.req;

import lombok.Data;

import java.io.Serializable;

/**
 * @create 2025/3/27 20:29
 */
@Data
public class TencentInstanceInfoReq implements Serializable {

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
}
