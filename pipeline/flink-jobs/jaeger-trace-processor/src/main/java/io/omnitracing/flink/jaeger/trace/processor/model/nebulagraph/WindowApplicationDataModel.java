package io.omnitracing.flink.jaeger.trace.processor.model.nebulagraph;

import lombok.Data;

import java.io.Serializable;
import java.util.HashSet;
import java.util.Set;

/**
 * @create 2024/11/12 15:03
 * @description 窗口内生成的所有点，全部聚拢在这个对象中
 */
@Data
public class WindowApplicationDataModel implements Serializable {

    private Set<VertexDataModel> vertexDataModelSet = new HashSet<>();

    private Set<EdgeDataModel> edgeDataModelSet = new HashSet<>();

}
