package io.omnitracing.flink.jaeger.trace.processor.model.nebulagraph;

/**
 * @create 2024/12/31 16:39
 * @description 关系详情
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
