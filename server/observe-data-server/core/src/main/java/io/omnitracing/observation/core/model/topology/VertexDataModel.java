package io.omnitracing.observation.core.model.topology;

import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * @create 2024/11/11 14:28
 * @description 点-数据模型
 */
@Data
@NoArgsConstructor
public class VertexDataModel {

    /**
     * 点id-唯一
     */
    private String id;

    /**
     * 节点属性
     */
    private List<Map<String,String>> tags;

}
