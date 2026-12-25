package io.omnitracing.flink.jaeger.trace.processor.model.nebulagraph;

import java.util.Set;

/**
 * @create 2024/11/12 11:38
 * @description
 */
public class TraceReduceModel {

    private Set<VertexDataModel> vertexDataModelSet;

    private Set<EdgeDataModel> edgeDataModelSet;

    public Set<VertexDataModel> getVertexDataModelSet() {
        return vertexDataModelSet;
    }

    public void setVertexDataModelSet(Set<VertexDataModel> vertexDataModelSet) {
        this.vertexDataModelSet = vertexDataModelSet;
    }

    public Set<EdgeDataModel> getEdgeDataModelSet() {
        return edgeDataModelSet;
    }

    public void setEdgeDataModelSet(Set<EdgeDataModel> edgeDataModelSet) {
        this.edgeDataModelSet = edgeDataModelSet;
    }
}
