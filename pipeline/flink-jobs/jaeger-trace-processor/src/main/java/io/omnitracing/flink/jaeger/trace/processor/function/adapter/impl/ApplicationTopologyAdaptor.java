package io.omnitracing.flink.jaeger.trace.processor.function.adapter.impl;

import com.google.common.collect.Lists;
import io.omnitracing.flink.jaeger.trace.processor.function.adapter.TopologyAdapter;
import io.omnitracing.flink.jaeger.trace.processor.model.jaeger.Span;
import io.omnitracing.flink.jaeger.trace.processor.model.nebulagraph.RelationDetail;
import io.omnitracing.flink.jaeger.trace.processor.model.nebulagraph.WindowApplicationDataModel;
import io.omnitracing.flink.jaeger.trace.processor.utils.SpanConvertUtils;

import java.util.List;
import java.util.Map;

/**
 * @date 2026/8/11
 * @description 应用拓扑适配器
 */
public class ApplicationTopologyAdaptor implements TopologyAdapter<WindowApplicationDataModel> {

    /**
     * 将每个trace的span集合转换为窗口数据
     *
     * @param spansMap
     * @return
     */
    @Override
    public List<WindowApplicationDataModel> convert(Map<String, List<Span>> spansMap) {
        List<WindowApplicationDataModel> appTopologyDataList = Lists.newArrayList();
        for (String traceId : spansMap.keySet()) {
            WindowApplicationDataModel protocolDataModel = new WindowApplicationDataModel();
            //经过窗口聚合之后的同一条traceId上的span数据
            List<Span> spanList = spansMap.get(traceId);
            //相同trace的数据-铺平
            List<RelationDetail> relationDetails = SpanConvertUtils.generateRelationDetails(spanList);

            for (RelationDetail relationDetail : relationDetails) {
                if (relationDetail == null) {
                    continue;
                }
                protocolDataModel.getVertexDataModelSet().add(relationDetail.getStartVid());
                protocolDataModel.getVertexDataModelSet().add(relationDetail.getEndVid());
                protocolDataModel.getEdgeDataModelSet().add(relationDetail.getEdge());
            }

            appTopologyDataList.add(protocolDataModel);
        }
        return appTopologyDataList;
    }
}
