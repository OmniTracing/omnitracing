package io.omnitracing.observation.datacollector.dto;

import com.alibaba.fastjson.annotation.JSONField;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * @date 2025/12/9
 * @description sql explain详情
 */
@Data
public class SqlExplainDetailDTO implements Serializable {

    /**
     * 格式
     */
    @JSONField(name = "Format")
    private String format;

    /**
     * explain数据详情
     */
    @JSONField(name = "Data")
    private ExplainFieldDataDetail data;

    @Data
    private static class ExplainFieldDataDetail implements Serializable{
        @JSONField(name = "Names")
        private List names;
        @JSONField(name = "Data")
        private List data;
    }

}
