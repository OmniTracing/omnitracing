package io.omnitracing.observation.core.web.response;

import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * @date 2026/8/10
 * @description 节点数据响应
 */
@Data
public class VertexDataResp {

    /**
     * 节点id
     */
    private String id;

    /**
     * 节点属性
     */
    private List<Map<String,String>> tags;

}
