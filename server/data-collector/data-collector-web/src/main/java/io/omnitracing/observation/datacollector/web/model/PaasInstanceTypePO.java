package io.omnitracing.observation.datacollector.web.model;

import lombok.Data;

/**
 * @create 2025/3/14 15:03
 */
@Data
public class PaasInstanceTypePO {

    /**
     * 类型，MySQL、Redis
     */
    private String type;

    /**
     * 数量
     */
    private Integer cnt;
}
