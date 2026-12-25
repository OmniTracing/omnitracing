package io.omnitracing.flink.otlp.trace.processor.function;

import io.omnitracing.flink.otlp.trace.processor.utils.ServiceNodeIdUtil;
import io.omnitracing.flink.otlp.trace.processor.model.nebulagraph.EdgeDataModel;
import io.omnitracing.flink.otlp.trace.processor.model.nebulagraph.ProtocolDataModel;
import io.omnitracing.flink.otlp.trace.processor.model.nebulagraph.RelationDetail;
import io.omnitracing.flink.otlp.trace.processor.model.nebulagraph.VertexDataModel;
import io.omnitracing.flink.otlp.trace.processor.model.otlp.*;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.apache.flink.configuration.Configuration;
import org.apache.flink.streaming.api.functions.ProcessFunction;
import org.apache.flink.util.CollectionUtil;
import org.apache.flink.util.Collector;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;


/**
 * @create 2024/12/30 16:52
 * @description 解析otlp协议处理器
 */
@Slf4j
public class OtlpProcessFunction extends ProcessFunction<OtlpData, ProtocolDataModel> {

    private static final String JAVA_APPLICATION = "java_application";

    @Override
    public void open(Configuration parameters) throws Exception {
        super.open(parameters);
    }

    @Override
    public void processElement(OtlpData otlpData, ProcessFunction<OtlpData, ProtocolDataModel>.Context context, Collector<ProtocolDataModel> collector) throws Exception {
        if (otlpData == null) {
            System.err.println("异常数据内容");
            return;
        }

        //将otlp协议转换为trace数据
        List<ResourceSpan> resourceSpans = otlpData.getResourceSpans();
        Set<String> traceIdSet = countTraceIdSet(resourceSpans);
        if (traceIdSet == null) {
            return;
        }
        ProtocolDataModel protocolDataModel = new ProtocolDataModel();

        for (String traceId : traceIdSet) {
            //将整条otlp协议的数据按照traceId分片拆解开来
            TraceData tracesData = convertResourceSpanFormTraceId(resourceSpans, traceId);
            for (ResourceSpan resourceSpan : tracesData.getResourceSpans()) {
                String serviceName = resourceSpan.getResource().getAttr("service.name");
                String namespace = resourceSpan.getResource().getAttr("service.namespace");
                if (!"prod".equals(namespace)) {
                    continue;
                }
                if (StringUtils.isEmpty(serviceName)) {
                    continue;
                }
                for (ScopeSpan scopeSpan : resourceSpan.getScopeSpans()) {
                    for (Span span : scopeSpan.getSpans()) {
                        RelationDetail relationDetail = null;
                        if ("SPAN_KIND_PRODUCER".equals(span.getKind())) {
                            relationDetail = this.buildMqProducerRelation(span, serviceName);
                        } else if ("SPAN_KIND_CONSUMER".equals(span.getKind())) {
                            relationDetail = this.buildMqConsumerRelation(span, serviceName);
                        } else if ("SPAN_KIND_CLIENT".equals(span.getKind())) {
                            //数据库类型的链路解析
                            if (span.isDbSystemSpan()) {
                                relationDetail = this.buildDbRelation(span, serviceName);
                            }
                        } else if ("SPAN_KIND_SERVER".equals(span.getKind())) {
                            if (span.isRpcSystemSpan()) {
                                //寻找它的parentSpanId从而绘制rpc调用链路
                                Resource clientResource = this.findResourceContainSpanId(tracesData, span.getParentSpanId());
                                if (clientResource == null) {
                                    log.error("异常节点");
                                    continue;
                                }
                                relationDetail = this.buildRpcInvokeRelation(clientResource, serviceName);
                            } else if (span.isDbSystemSpan()) {
                                relationDetail = this.buildDbRelation(span, serviceName);
                            }
                        }
                        if (relationDetail == null) {
                            continue;
                        }
                        protocolDataModel.getVertexDataModelSet().add(relationDetail.getStartVid());
                        protocolDataModel.getVertexDataModelSet().add(relationDetail.getEndVid());
                        protocolDataModel.getEdgeDataModelSet().add(relationDetail.getEdge());
                    }
                }
            }
            protocolDataModel.setTraceId(tracesData.getTraceId());
        }
        collector.collect(protocolDataModel);
    }


    /**
     * 寻找包含spanId的资源对象
     *
     * @param spanId
     * @return
     */
    private Resource findResourceContainSpanId(TraceData traceData, String spanId) {
        if (StringUtils.isEmpty(spanId)) {
            return null;
        }
        for (ResourceSpan resourceSpan : traceData.getResourceSpans()) {
            for (ScopeSpan scopeSpan : resourceSpan.getScopeSpans()) {
                for (Span span : scopeSpan.getSpans()) {
                    if (spanId.equals(span.getSpanId())) {
                        return resourceSpan.getResource();
                    }
                }
            }
        }
        return null;
    }


    /**
     * 构建rpc调用关系对象
     *
     * @param clientResource
     * @param providerServiceName
     * @return
     */
    private RelationDetail buildRpcInvokeRelation(Resource clientResource, String providerServiceName) {
        String clientServiceName = clientResource.getAttr("service.name");
        VertexDataModel client = new VertexDataModel();
        client.setId(ServiceNodeIdUtil.generateServiceId(clientServiceName));
        client.setName(clientServiceName);
        client.setType(JAVA_APPLICATION);

        VertexDataModel server = new VertexDataModel();
        server.setId(ServiceNodeIdUtil.generateServiceId(providerServiceName));
        server.setType(JAVA_APPLICATION);
        server.setName(providerServiceName);

        EdgeDataModel edge = new EdgeDataModel();
        edge.setEndVid(server.getId());
        edge.setStartVid(client.getId());

        RelationDetail relationDetail = new RelationDetail();
        relationDetail.setEdge(edge);
        relationDetail.setStartVid(client);
        relationDetail.setEndVid(server);
        return relationDetail;
    }

    /**
     * 计算db之间的关系
     *
     * @param span
     * @param serviceName
     * @return
     */
    private RelationDetail buildDbRelation(Span span, String serviceName) {
        Integer dbPort = span.getAttrIntValue("net.peer.port");
        if (dbPort == null) {
            dbPort = span.getAttrIntValue("net.sock.peer.port");
        }

        String dbIp = span.getAttrStrValue("net.peer.name");
        if (StringUtils.isEmpty(dbIp)) {
            dbIp = span.getAttrStrValue("net.sock.peer.name");
        }

        RelationDetail relationDetail = new RelationDetail();
        String dbAddress = dbIp + ":" + dbPort;
        String dbSystem = span.getAttrStrValue("db.system", "unknown-db-system");
        VertexDataModel dbServerNode = new VertexDataModel();
        dbServerNode.setType(dbSystem);
        dbServerNode.setName(dbAddress);
        if ("mysql".equals(dbSystem)) {
            dbServerNode.getAttrs().put("db.name", span.getAttrStrValue("db.name", "unknown-db-name"));
        }
        dbServerNode.setId(ServiceNodeIdUtil.generateServiceId(dbAddress));
        relationDetail.setEndVid(dbServerNode);

        VertexDataModel clientNode = new VertexDataModel();
        clientNode.setName(serviceName);
        clientNode.setType(JAVA_APPLICATION);
        clientNode.setId(ServiceNodeIdUtil.generateServiceId(serviceName));
        relationDetail.setStartVid(clientNode);

        EdgeDataModel edge = new EdgeDataModel();
        edge.setStartVid(clientNode.getId());
        edge.setEndVid(dbServerNode.getId());
        relationDetail.setEdge(edge);
        return relationDetail;
    }


    /**
     * 消息消费关联模型
     *
     * @param span
     * @param serviceName
     * @return
     */
    private RelationDetail buildMqConsumerRelation(Span span, String serviceName) {
        //mq消费者
        AttributeValue topicAttr = span.getAttributeValue("messaging.destination.name");
        AttributeValue messagingSystem = span.getAttributeValue("messaging.system");
        RelationDetail relationDetail = new RelationDetail();

        VertexDataModel topic = new VertexDataModel();
        topic.setName(topicAttr.getStringValue());
        topic.setType(messagingSystem.getStringValue());
        topic.setId(ServiceNodeIdUtil.generateServiceId(topicAttr.getStringValue()));
        relationDetail.setStartVid(topic);

        VertexDataModel consumerNode = new VertexDataModel();
        consumerNode.setName(serviceName);
        consumerNode.setType(JAVA_APPLICATION);
        consumerNode.setId(ServiceNodeIdUtil.generateServiceId(serviceName));
        relationDetail.setEndVid(consumerNode);

        EdgeDataModel edge = new EdgeDataModel();
        edge.setStartVid(topic.getId());
        edge.setEndVid(consumerNode.getId());
        relationDetail.setEdge(edge);
        return relationDetail;
    }

    /**
     * 构建消息发送者关系链路
     *
     * @param span
     * @param serviceName
     * @return
     */
    private RelationDetail buildMqProducerRelation(Span span, String serviceName) {
        AttributeValue topicAttr = span.getAttributeValue("messaging.destination.name");
        AttributeValue messagingSystem = span.getAttributeValue("messaging.system");
        RelationDetail relationDetail = new RelationDetail();

        VertexDataModel topic = new VertexDataModel();
        topic.setName(topicAttr.getStringValue());
        topic.setType(messagingSystem.getStringValue());
        topic.setId(ServiceNodeIdUtil.generateServiceId(topicAttr.getStringValue()));
        relationDetail.setEndVid(topic);

        VertexDataModel producer = new VertexDataModel();
        producer.setName(serviceName);
        producer.setType(JAVA_APPLICATION);
        producer.setId(ServiceNodeIdUtil.generateServiceId(serviceName));
        relationDetail.setStartVid(producer);

        EdgeDataModel edge = new EdgeDataModel();
        edge.setStartVid(producer.getId());
        edge.setEndVid(topic.getId());
        relationDetail.setEdge(edge);
        return relationDetail;
    }

    /**
     * 将resourceSpan里面指定traceId模块的数据给解析出来
     *
     * @param resourceSpans
     * @param traceId
     * @return
     */
    private static TraceData convertResourceSpanFormTraceId(List<ResourceSpan> resourceSpans, String traceId) {
        if (traceId == null) {
            return null;
        }
        try {
            TraceData traceData = new TraceData();
            List<ResourceSpan> sameTraceResourceSpanList = new ArrayList<>();
            for (ResourceSpan resourceSpan : resourceSpans) {
                Resource currentResource = resourceSpan.getResource();
                List<ScopeSpan> currentScopeSpans = new ArrayList<>();
                for (ScopeSpan scopeSpan : resourceSpan.getScopeSpans()) {
                    ScopeSpan currentScopeSpan = new ScopeSpan();
                    List<Span> tempSpans = new ArrayList<>();
                    for (Span span : scopeSpan.getSpans()) {
                        if (traceId.equals(span.getTraceId())) {
                            tempSpans.add(span);
                        }
                    }
                    //相同traceId的span合并在一起
                    if (!CollectionUtil.isNullOrEmpty(tempSpans)) {
                        currentScopeSpan.setSpans(tempSpans);
                        currentScopeSpans.add(currentScopeSpan);
                    }
                }
                ResourceSpan finalResourceSpan = new ResourceSpan();
                finalResourceSpan.setResource(currentResource);
                finalResourceSpan.setScopeSpans(currentScopeSpans);
                sameTraceResourceSpanList.add(finalResourceSpan);
            }
            traceData.setResourceSpans(sameTraceResourceSpanList);
            traceData.setTraceId(traceId);
            return traceData;
        } catch (Exception e) {
            log.error("parse resource span failed", e);
        }
        return null;
    }

    /**
     * 根据resourceSpan集合统计处所有的traceId内容
     *
     * @return
     */
    private static Set<String> countTraceIdSet(List<ResourceSpan> resourceSpans) {
        if (resourceSpans == null || resourceSpans.isEmpty()) {
            return null;
        }
        Set<String> traceIdSet = new HashSet<>();
        for (ResourceSpan resourceSpan : resourceSpans) {
            for (ScopeSpan scopeSpan : resourceSpan.getScopeSpans()) {
                for (Span span : scopeSpan.getSpans()) {
                    traceIdSet.add(span.getTraceId());
                }
            }
        }
        return traceIdSet;
    }

}
