package io.omnitracing.observation.datacollector.dto;

import com.alibaba.fastjson.annotation.JSONField;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * @date 2025/12/9
 * @description sql explain 前后变化
 */
@Data
public class SqlExplainDTO implements Serializable {

    @JSONField(name = "Before")
    private List<SqlExplainDetailDTO> before;

    @JSONField(name = "After")
    private List<SqlExplainDetailDTO> after;

}
