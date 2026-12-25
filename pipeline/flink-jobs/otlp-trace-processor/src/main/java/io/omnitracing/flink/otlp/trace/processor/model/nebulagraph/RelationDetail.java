package io.omnitracing.flink.otlp.trace.processor.model.nebulagraph;

/**
 * @create 2024/12/31 16:39
 * @description
 */
public class RelationDetail {

    private VertexDataModel startVid;

    private VertexDataModel endVid;

    private EdgeDataModel edge;

    public VertexDataModel getStartVid() {
        return startVid;
    }

    public void setStartVid(VertexDataModel startVid) {
        this.startVid = startVid;
    }

    public VertexDataModel getEndVid() {
        return endVid;
    }

    public void setEndVid(VertexDataModel endVid) {
        this.endVid = endVid;
    }

    public EdgeDataModel getEdge() {
        return edge;
    }

    public void setEdge(EdgeDataModel edge) {
        this.edge = edge;
    }
}
