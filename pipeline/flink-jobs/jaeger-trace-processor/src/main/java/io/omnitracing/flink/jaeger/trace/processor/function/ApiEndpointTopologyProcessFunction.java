package io.omnitracing.flink.jaeger.trace.processor.function;

import io.omnitracing.flink.jaeger.trace.processor.constants.TopologyConstants;
import io.omnitracing.flink.jaeger.trace.processor.function.adapter.impl.ApiEndpointTopologyAdaptor;
import io.omnitracing.flink.jaeger.trace.processor.model.jaeger.Span;
import io.omnitracing.flink.jaeger.trace.processor.model.jaeger.SpanWindowCollector;
import io.omnitracing.flink.jaeger.trace.processor.model.nebulagraph.*;
import lombok.extern.slf4j.Slf4j;
import org.apache.flink.configuration.Configuration;
import org.apache.flink.streaming.api.functions.ProcessFunction;
import org.apache.flink.util.Collector;

import java.util.*;

import static io.omnitracing.flink.jaeger.trace.processor.cache.TopologyCacheManager.API_ENDPOINT_EDGE_CACHE;
import static io.omnitracing.flink.jaeger.trace.processor.cache.TopologyCacheManager.API_ENDPOINT_VERTEX_CACHE;


/**
 * @create 2024/12/30 16:52
 * @description 解析jaeger协议处理器-拓扑解析处理
 */
@Slf4j
public class ApiEndpointTopologyProcessFunction extends ProcessFunction<SpanWindowCollector, WindowApiEndpointModel> {

    private ApiEndpointTopologyAdaptor apiEndpointTopologyAdaptor;

    @Override
    public void open(Configuration parameters) throws Exception {
        super.open(parameters);
        this.apiEndpointTopologyAdaptor = new ApiEndpointTopologyAdaptor();
    }

    @Override
    public void processElement(SpanWindowCollector spanWindowCollector, ProcessFunction<SpanWindowCollector, WindowApiEndpointModel>.Context context, Collector<WindowApiEndpointModel> collector) throws Exception {
        try {
            Map<String, List<Span>> spansMap = new HashMap<>();
            for (Span span : spanWindowCollector.getSpans()) {
                spansMap.computeIfAbsent(span.getTraceId(), traceId -> new ArrayList<>()).add(span);
            }
            //应用维度的拓扑数据集合
            List<WindowApiEndpointModel> windowApiEndpointModels = apiEndpointTopologyAdaptor.convert(spansMap);
            windowApiEndpointModels = this.filterWindowDataInCache(windowApiEndpointModels);
            collectApplicationWindows(windowApiEndpointModels, collector);
        } catch (Exception e) {
            log.error("process span window collector error", e);
        }
    }

    /**
     * 采集数据
     *
     * @param windowApiEndpointModels
     * @param collector
     */
    private void collectApplicationWindows(List<WindowApiEndpointModel> windowApiEndpointModels, Collector collector) {
        for (WindowApiEndpointModel windowApiEndpointModel : windowApiEndpointModels) {
            if (windowApiEndpointModel == null || (windowApiEndpointModel.getEdgeDataSets().size() == 0 && windowApiEndpointModel.getApiEndpointSets().size() == 0)) {
                return;
            }
            collector.collect(windowApiEndpointModel);
        }
    }

    /**
     * 过滤重复的点数据和边数据，减少下游sink量级
     *
     * @param needSinkDataList
     * @return
     */
    private List<WindowApiEndpointModel> filterWindowDataInCache(List<WindowApiEndpointModel> needSinkDataList) {
        long currentTime = System.currentTimeMillis();
        List<WindowApiEndpointModel> resultList = new ArrayList<>();

        for (WindowApiEndpointModel windowApiEndpointModel : needSinkDataList) {
            if (windowApiEndpointModel == null) {
                continue;
            }

            Set<ApiEndpointModel> apiEndpointModels = windowApiEndpointModel.getApiEndpointSets();
            Set<EdgeDataModel> edgeDataModels = windowApiEndpointModel.getEdgeDataSets();
            WindowApiEndpointModel apiEndpointModelWindow = new WindowApiEndpointModel();
            Set<ApiEndpointModel> needSinkVertexSet = new HashSet<>();
            Set<EdgeDataModel> needSinkEdgeSet = new HashSet<>();

            for (ApiEndpointModel apiEndpointModel : apiEndpointModels) {
                String vertexKey = String.format(TopologyConstants.VERTEX_KEY, apiEndpointModel.getVid());
                if (API_ENDPOINT_VERTEX_CACHE.getIfPresent(vertexKey) == null) {
                    needSinkVertexSet.add(apiEndpointModel);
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

            apiEndpointModelWindow.setEdgeDataSets(needSinkEdgeSet);
            apiEndpointModelWindow.setApiEndpointSets(needSinkVertexSet);
            resultList.add(apiEndpointModelWindow);
        }
        return resultList;
    }



}
