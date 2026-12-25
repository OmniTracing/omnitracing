package io.omnitracing.observation.datacollector.dto;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serializable;

/**
 * @create 2025/3/14 14:37
 */
@Data
@Accessors(chain = true)
public class PaasInstanceTypeInfoDTO implements Serializable {

    /**
     * 名称
     */
    private String name;

    /**
     * 类型，MySQL、Redis
     */
    private String type;

    /**
     * 实例数量
     */
    private Integer count;

}
