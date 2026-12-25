package io.omnitracing.observation.datacollector.dto;

import lombok.Data;

import java.io.Serializable;

/**
 * 地域信息
 * @create 2024/12/9 19:42
 */
@Data
public class RegionDTO implements Serializable {

    /**
     * 地域id
     */
    private String region;

    /**
     * 地域名称
     */
    private String name;

    /**
     * 地域id
     */
    private Integer regionId;
}
