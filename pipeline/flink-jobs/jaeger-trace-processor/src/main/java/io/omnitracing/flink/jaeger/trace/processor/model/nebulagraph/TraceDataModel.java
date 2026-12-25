package io.omnitracing.flink.jaeger.trace.processor.model.nebulagraph;


import java.util.List;

/**
 * @create 2024/11/7 19:37
 * @description 服务-点模型
 */
public class TraceDataModel {

    private String traceId;

    //采集器的id，一条完整的trace一定会单独在一个collector上
    private Integer collectorId;

    private List<SpanModel> spanModelList;

    public String getTraceId() {
        return traceId;
    }

    public void setTraceId(String traceId) {
        this.traceId = traceId;
    }

    public List<SpanModel> getSpanModelList() {
        return spanModelList;
    }

    public void setSpanModelList(List<SpanModel> spanModelList) {
        this.spanModelList = spanModelList;
    }

    public Integer getCollectorId() {
        return collectorId;
    }

    public void setCollectorId(Integer collectorId) {
        this.collectorId = collectorId;
    }


    @Override
    public String toString() {
        return "TraceDataModel{" +
                "traceId='" + traceId + '\'' +
                ", collectorId=" + collectorId +
                ", spanModelList=" + spanModelList +
                '}';
    }
}
