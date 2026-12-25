package io.omnitracing.flink.jaeger.trace.processor.function;

import io.omnitracing.flink.jaeger.trace.processor.constants.TopologyConstants;
import io.omnitracing.flink.jaeger.trace.processor.function.adapter.impl.ApplicationTopologyAdaptor;
import io.omnitracing.flink.jaeger.trace.processor.model.jaeger.Span;
import io.omnitracing.flink.jaeger.trace.processor.model.jaeger.SpanWindowCollector;
import io.omnitracing.flink.jaeger.trace.processor.model.nebulagraph.*;
import lombok.extern.slf4j.Slf4j;
import org.apache.flink.configuration.Configuration;
import org.apache.flink.streaming.api.functions.ProcessFunction;
import org.apache.flink.util.Collector;

import java.util.*;

import static io.omnitracing.flink.jaeger.trace.processor.cache.TopologyCacheManager.*;


/**
 * @create 2024/12/30 16:52
 * @description 解析jaeger协议处理器-拓扑解析处理
 */
@Slf4j
public class ApplicationTopologyProcessFunction extends ProcessFunction<SpanWindowCollector, WindowApplicationDataModel> {

    private ApplicationTopologyAdaptor applicationTopologyAdaptor;

    @Override
    public void open(Configuration parameters) throws Exception {
        super.open(parameters);
        this.applicationTopologyAdaptor = new ApplicationTopologyAdaptor();
    }

    @Override
    public void processElement(SpanWindowCollector spanWindowCollector, ProcessFunction<SpanWindowCollector, WindowApplicationDataModel>.Context context, Collector<WindowApplicationDataModel> collector) throws Exception {
        try {
            Map<String, List<Span>> spansMap = new HashMap<>();
            for (Span span : spanWindowCollector.getSpans()) {
                spansMap.computeIfAbsent(span.getTraceId(), traceId -> new ArrayList<>()).add(span);
            }
            //应用维度的拓扑数据集合
            List<WindowApplicationDataModel> appTopologyDataList = applicationTopologyAdaptor.convert(spansMap);

            //过滤重复的点数据和边数据，减少下游sink量级
            List<WindowApplicationDataModel> appTopologyFilterDataList = this.filterWindowDataInCache(appTopologyDataList);
            collectApplicationWindows(appTopologyFilterDataList, collector);
        } catch (Exception e) {
            log.error("process span window collector error", e);
        }
    }

    /**
     * 采集数据
     *
     * @param windowDataModels
     * @param collector
     */
    private void collectApplicationWindows(List<WindowApplicationDataModel> windowDataModels, Collector collector) {
        for (WindowApplicationDataModel windowDataModel : windowDataModels) {
            if (windowDataModel == null || (windowDataModel.getVertexDataModelSet().size() == 0 && windowDataModel.getEdgeDataModelSet().size() == 0)) {
                return;
            }
            collector.collect(windowDataModel);
        }
    }

    /**
     * 过滤重复的点数据和边数据，减少下游sink量级
     *
     * @param needSinkDataList
     * @return
     */
    private List<WindowApplicationDataModel> filterWindowDataInCache(List<WindowApplicationDataModel> needSinkDataList) {
        long currentTime = System.currentTimeMillis();
        List<WindowApplicationDataModel> resultList = new ArrayList<>();
        for (WindowApplicationDataModel windowDataModel : needSinkDataList) {
            Set<VertexDataModel> vertexDataModels = windowDataModel.getVertexDataModelSet();
            Set<EdgeDataModel> edgeDataModels = windowDataModel.getEdgeDataModelSet();
            WindowApplicationDataModel needSinkWindowDataModel = new WindowApplicationDataModel();
            Set<VertexDataModel> needSinkVertexSet = new HashSet<>();
            Set<EdgeDataModel> needSinkEdgeSet = new HashSet<>();

            for (VertexDataModel vertexDataModel : vertexDataModels) {
                String vertexKey = String.format(TopologyConstants.VERTEX_KEY, vertexDataModel.getId());
                if (API_ENDPOINT_VERTEX_CACHE.getIfPresent(vertexKey) == null) {
                    needSinkVertexSet.add(vertexDataModel);
                    API_ENDPOINT_VERTEX_CACHE.put(vertexKey, currentTime);
                }
            }

            for (EdgeDataModel edgeDataModel : edgeDataModels) {
                String edgeKey = String.format(TopologyConstants.EDGE_KEY, edgeDataModel.getStartVid(), edgeDataModel.getEndVid());
                if (API_ENDPOINT_EDGE_CACHE.getIfPresent(edgeKey) == null) {
                    needSinkEdgeSet.add(edgeDataModel);
                    API_ENDPOINT_EDGE_CACHE.put(edgeKey, currentTime);
                }
            }
            needSinkWindowDataModel.setEdgeDataModelSet(needSinkEdgeSet);
            needSinkWindowDataModel.setVertexDataModelSet(needSinkVertexSet);
            resultList.add(needSinkWindowDataModel);
        }
        return resultList;
    }

}
