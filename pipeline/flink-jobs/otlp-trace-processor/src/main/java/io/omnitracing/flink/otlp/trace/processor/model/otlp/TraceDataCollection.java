package io.omnitracing.flink.otlp.trace.processor.model.otlp;

import java.util.List;

/**
 * @date 2025/2/12
 * @description trace数据集合
 */
public class TraceDataCollection {

    private List<TraceData> traceDataList;

    public List<TraceData> getTraceDataList() {
        return traceDataList;
    }

    public void setTraceDataList(List<TraceData> traceDataList) {
        this.traceDataList = traceDataList;
    }
}
