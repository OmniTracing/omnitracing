package io.omnitracing.flink.jaeger.trace.processor.model.nebulagraph;

import java.io.Serializable;
import java.util.HashSet;
import java.util.Set;

/**
 * @create 2024/11/12 15:03
 * @description 单条协议数据解析后的结果数据
 */
public class ProtocolDataModel implements Serializable {

    private String traceId;

    private Set<VertexDataModel> vertexDataModelSet = new HashSet<>();

    private Set<EdgeDataModel> edgeDataModelSet = new HashSet<>();

    public Set<EdgeDataModel> getEdgeDataModelSet() {
        return edgeDataModelSet;
    }

    public void setEdgeDataModelSet(Set<EdgeDataModel> edgeDataModelSet) {
        this.edgeDataModelSet = edgeDataModelSet;
    }

    public Set<VertexDataModel> getVertexDataModelSet() {
        return vertexDataModelSet;
    }

    public void setVertexDataModelSet(Set<VertexDataModel> vertexDataModelSet) {
        this.vertexDataModelSet = vertexDataModelSet;
    }

    public String getTraceId() {
//        if (traceId == null) {
//            traceId = UUID.randomUUID().toString();
//        }
        return traceId;
    }

    public void setTraceId(String traceId) {
        this.traceId = traceId;
    }

    @Override
    public String toString() {
        return "ProtocolDataModel{" +
                "traceId='" + traceId + '\'' +
                ", vertexDataModelSet=" + vertexDataModelSet +
                ", edgeDataModelSet=" + edgeDataModelSet +
                '}';
    }
}
