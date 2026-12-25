package io.omnitracing.observation.datacollector.dto;

import com.alibaba.fastjson.annotation.JSONField;
import lombok.Data;

import java.io.Serializable;

/**
 * @date 2025/12/9
 * @description sql耗时信息DTO
 */
@Data
public class SqlCostDTO implements Serializable {

    private static final long serialVersionUID = 11898678629376710L;

    /**
     * 优化前耗时
     */
    @JSONField(name = "Before")
    private Double before;

    /**
     * 优化后耗时
     */
    @JSONField(name = "After")
    private Double after;

    /**
     * 比例
     */
    @JSONField(name = "Ratio")
    private Integer ratio;
}
