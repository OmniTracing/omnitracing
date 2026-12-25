package io.omnitracing.flink.jaeger.trace.processor.function.adapter.impl;

import com.alibaba.fastjson.JSON;
import com.google.common.collect.Maps;
import io.omnitracing.flink.jaeger.trace.processor.function.adapter.TopologyAdapter;
import io.omnitracing.flink.jaeger.trace.processor.model.nebulagraph.ApiEndpointModel;
import io.omnitracing.flink.jaeger.trace.processor.model.jaeger.Span;
import io.omnitracing.flink.jaeger.trace.processor.model.nebulagraph.EdgeDataModel;
import io.omnitracing.flink.jaeger.trace.processor.model.nebulagraph.WindowApiEndpointModel;
import io.omnitracing.flink.jaeger.trace.processor.utils.ShortHashUtil;
import io.omnitracing.flink.jaeger.trace.processor.utils.SpanConvertUtils;
import lombok.extern.slf4j.Slf4j;

import java.util.*;
import java.util.stream.Collectors;

/**
 * @date 2026/8/11
 * @description 服务端点-拓扑适配器
 */
@Slf4j
public class ApiEndpointTopologyAdaptor implements TopologyAdapter<WindowApiEndpointModel> {

    private final String SERVER = "server";
    private final String HTTP = "http";
    private final String APACHE_DUBBO = "apache_dubbo";

    /**
     * 将每个trace的span集合转换为窗口数据
     *
     * @param spansMap
     * @return
     */
    @Override
    public List<WindowApiEndpointModel> convert(Map<String, List<Span>> spansMap) {

        List<WindowApiEndpointModel> windowApiEndpointModels = new ArrayList<>();
        for (String traceId : spansMap.keySet()) {
            //经过窗口聚合之后的同一条traceId上的span数据
            List<Span> spanList = spansMap.get(traceId);
            Map<String, Span> spanMap = spanList.stream().collect(Collectors.toMap(Span::getSpanId, span -> span));

            Set<ApiEndpointModel> apiEndpointModels = new HashSet<>();
            Set<EdgeDataModel> edgeDataModels = new HashSet<>();

            for (Span span : spanList) {
                String spanKind = span.getTagValue("span.kind");
                if (!SERVER.equals(spanKind)) {
                    continue;
                }

                ApiEndpointModel serverEndpoint = generateApiEndpoint(span);
                if (serverEndpoint == null) {
                    continue;
                }
                apiEndpointModels.add(serverEndpoint);

                //查询上游调用方
                Span tempClientSpan = SpanConvertUtils.findParentSpan(span, spanMap);
                if (tempClientSpan == null) {
                    continue;
                }

                Span acticallyParentServerSpan = SpanConvertUtils.findParentSpan(tempClientSpan, spanMap);
                if (acticallyParentServerSpan == null) {
                    continue;
                }

                ApiEndpointModel clientEndpoint = generateApiEndpoint(acticallyParentServerSpan);
                if (clientEndpoint == null) {
                    continue;
                }

                apiEndpointModels.add(clientEndpoint);
                EdgeDataModel edgeDataModel = new EdgeDataModel();
                edgeDataModel.setStartVid(clientEndpoint.getVid());
                edgeDataModel.setEndVid(serverEndpoint.getVid());
                edgeDataModels.add(edgeDataModel);
            }

            WindowApiEndpointModel windowApiEndpointModel = new WindowApiEndpointModel();
            windowApiEndpointModel.setApiEndpointSets(apiEndpointModels);
            windowApiEndpointModel.setEdgeDataSets(edgeDataModels);
            windowApiEndpointModels.add(windowApiEndpointModel);
        }
        return windowApiEndpointModels;
    }

    /**
     * 生成服务端点
     *
     * @param span
     * @return
     */
    private ApiEndpointModel generateApiEndpoint(Span span) {
        String httpSchema = span.getTagValue("http.scheme");
        String rpcSystem = span.getTagValue("rpc.system");

        if (!HTTP.equals(httpSchema) && !APACHE_DUBBO.equals(rpcSystem)) {
            return null;
        }

        if (HTTP.equals(httpSchema)) {
            return generateHttpApiEndpoint(span);
        }
        return generateRpcApiEndpoint(span);
    }

    private ApiEndpointModel generateHttpApiEndpoint(Span span) {
        String serviceName = span.getProcess().getServiceName();
        String namespace = span.getNamespace();
        String httpSchema = span.getTagValue("http.scheme");
        String httpRoute = span.getTagValue("http.route");
        String httpMethod = span.getTagValue("http.method");

        String vid = ShortHashUtil.hash(String.format("%s::%s::%s::%s::%s", namespace, serviceName, httpSchema, httpRoute, httpMethod));
        String endpointId = String.format("%s %s", httpMethod, httpRoute);
        Map<String, String> extAttr = Maps.newHashMap();
        ApiEndpointModel model = ApiEndpointModel.builder()
                .vid(vid)
                .endpointId(endpointId)
                .type(HTTP)
                .serviceName(serviceName)
                .attrs(JSON.toJSONString(extAttr))
                .namespace(namespace)
                .lastRequestTime(System.currentTimeMillis() / 1000)
                .build();
        return model;
    }

    private ApiEndpointModel generateRpcApiEndpoint(Span span) {
        String serviceName = span.getProcess().getServiceName();
        String namespace = span.getNamespace();
        String rpcSystem = span.getTagValue("rpc.system");
        String rpcMethod = span.getTagValue("rpc.method");
        String rpcService = span.getTagValue("rpc.service");

        String vid = ShortHashUtil.hash(String.format("%s::%s::%s::%s::%s", namespace, serviceName, rpcSystem, rpcService, rpcMethod));
        String endpointId = String.format("%s/%s", rpcService, rpcMethod);
        Map<String, String> extAttr = Maps.newHashMap();
        ApiEndpointModel model = ApiEndpointModel.builder()
                .vid(vid)
                .endpointId(endpointId)
                .type(APACHE_DUBBO)
                .serviceName(serviceName)
                .attrs(JSON.toJSONString(extAttr))
                .namespace(namespace)
                .lastRequestTime(System.currentTimeMillis() / 1000)
                .build();
        return model;
    }
}

