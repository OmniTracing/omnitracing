package io.omnitracing.flink.jaeger.trace.processor.utils;

import com.alibaba.fastjson.JSON;
import com.google.common.collect.Lists;
import io.omnitracing.flink.jaeger.trace.processor.utils.ServiceNodeIdUtil;
import io.omnitracing.flink.jaeger.trace.processor.model.jaeger.Span;
import io.omnitracing.flink.jaeger.trace.processor.model.nebulagraph.EdgeDataModel;
import io.omnitracing.flink.jaeger.trace.processor.model.nebulagraph.RelationDetail;
import io.omnitracing.flink.jaeger.trace.processor.model.nebulagraph.VertexDataModel;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.collections4.CollectionUtils;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static io.omnitracing.flink.jaeger.trace.processor.constants.TopologyConstants.*;

/**
 * @date 2026/8/11
 * @description span转换工具类
 */
@Slf4j
public class SpanConvertUtils {

    /**
     * 构建关系详情
     *
     * @param spanList
     * @return
     */
    public static List<RelationDetail> generateRelationDetails(List<Span> spanList) {
        List<RelationDetail> relationDetails = Lists.newArrayList();
        for (Span span : spanList) {
            String serviceName = span.getProcess().getServiceName();
            String spanKind = span.getTagValue("span.kind");
            if ("client".equals(spanKind)) {
                RelationDetail relationDetail = generateDbRelation(span, serviceName);
                relationDetails.add(relationDetail);
            } else if ("server".equals(spanKind)) {
                if (CollectionUtils.isEmpty(span.getReferences())) {
                    continue;
                }

                String clientSpanId = span.getReferences().get(0).getSpanId();
                Span clientSpan = findSpan(spanList, clientSpanId);
                if (clientSpan == null) {
                    continue;
                }

                relationDetails.add(generateRequestInvokeRelation(clientSpan, serviceName));
            } else if ("producer".equals(spanKind)) {
                relationDetails.add(generateMqProducerRelation(span, serviceName));
            } else if ("consumer".equals(spanKind)) {
                relationDetails.add(generateMqConsumerRelation(span, serviceName));
            }
        }
        return relationDetails;
    }

    /**
     * 构建db之间的关系
     *
     * @param span
     * @param serviceName
     * @return
     */
    public static RelationDetail generateDbRelation(Span span, String serviceName) {
        String dbSystem = span.getTagValue("db.system");
        if (REDIS.equals(dbSystem)) {
            return generateRedisRelation(span, serviceName);
        } else if (MYSQL.equals(dbSystem)) {
            return generateMySQLRelation(span, serviceName);
        } else if (ELASTICSEARCH.equals(dbSystem)) {
            return generateElasticSearchRelation(span, serviceName);
        } else if (MONGODB.equals(dbSystem)) {
            return generateMongoDBRelation(span, serviceName);
        }
        return null;
    }


    /**
     * 寻找包含spanId的资源对象
     *
     * @param spanId
     * @return
     */
    public static Span findSpan(List<Span> spanList, String spanId) {
        for (Span span : spanList) {
            if (span.getSpanId().equals(spanId)) {
                return span;
            }
        }
        return null;
    }

    public static Span findParentSpan(Span span,Map<String,Span> spanMap) {
        if (span == null || CollectionUtils.isEmpty(span.getReferences())) {
            return null;
        }
        //查询上游调用方
        String parentSpanId = span.getReferences().get(0).getSpanId();
        return spanMap.get(parentSpanId);
    }


    /**
     * 构建服务之间的调用关系对象
     *
     * @param providerServiceName
     * @return
     */
    public static RelationDetail generateRequestInvokeRelation(Span clientSpan, String providerServiceName) {
        String clientServiceName = clientSpan.getProcess().getServiceName();
        String namespace = clientSpan.getNamespace();
        VertexDataModel client = new VertexDataModel(generateServiceNodeIdByNamespace(clientServiceName, namespace), clientServiceName, JAVA_APPLICATION, namespace);
        VertexDataModel server = new VertexDataModel(generateServiceNodeIdByNamespace(providerServiceName, namespace), providerServiceName, JAVA_APPLICATION, namespace);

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
     * 计算mongodb之间的关系
     *
     * @param span
     * @param serviceName
     * @return
     */
    public static RelationDetail generateMongoDBRelation(Span span, String serviceName) {
        Long dbPort = span.getTagLongValue("net.peer.port");
        String dbIp = span.getTagValue("net.peer.name");
        RelationDetail relationDetail = new RelationDetail();
        String dbAddress = dbIp + ":" + dbPort;
        String databaseName = span.getTagValue("db.name", "unknown-dbname");
        Map<String, String> attrs = new HashMap<>();
        attrs.put("db.name", databaseName);
        String namespace = span.getNamespace();
        VertexDataModel mongoDBServerNode = new VertexDataModel(
                ServiceNodeIdUtil.generateServiceId(dbAddress + "//" + databaseName),
                dbAddress,
                MONGODB,
                namespace,
                attrs
        );
        relationDetail.setEndVid(mongoDBServerNode);
        VertexDataModel clientNode = new VertexDataModel(
                generateServiceNodeIdByNamespace(serviceName, namespace),
                serviceName,
                JAVA_APPLICATION,
                namespace);
        relationDetail.setStartVid(clientNode);

        EdgeDataModel edge = new EdgeDataModel();
        edge.setStartVid(clientNode.getId());
        edge.setEndVid(mongoDBServerNode.getId());
        relationDetail.setEdge(edge);
        return relationDetail;
    }

    /**
     * 计算db之间的关系
     *
     * @param span
     * @param serviceName
     * @return
     */
    public static RelationDetail generateMySQLRelation(Span span, String serviceName) {
        Long dbPort = span.getTagLongValue("net.peer.port");
        String dbIp = span.getTagValue("net.peer.name");
        RelationDetail relationDetail = new RelationDetail();
        String dbAddress = dbIp + ":" + dbPort;
        String databaseName = span.getTagValue("db.name", "unknown-dbname");
        Map<String, String> attrs = new HashMap<>();
        attrs.put("db.name", databaseName);

        String namespace = span.getNamespace();
        VertexDataModel dbServerNode = new VertexDataModel(
                ServiceNodeIdUtil.generateServiceId(dbAddress + "//" + databaseName),
                dbAddress,
                MYSQL,
                namespace,
                attrs
        );
        relationDetail.setEndVid(dbServerNode);

        VertexDataModel clientNode = new VertexDataModel(
                generateServiceNodeIdByNamespace(serviceName, namespace),
                serviceName,
                JAVA_APPLICATION,
                namespace);
        relationDetail.setStartVid(clientNode);

        EdgeDataModel edge = new EdgeDataModel();
        edge.setStartVid(clientNode.getId());
        edge.setEndVid(dbServerNode.getId());
        relationDetail.setEdge(edge);
        return relationDetail;
    }

    /**
     * 计算db之间的关系
     *
     * @param span
     * @param serviceName
     * @return
     */
    public static RelationDetail generateRedisRelation(Span span, String serviceName) {
        Long dbPort = span.getTagLongValue("net.sock.peer.port");
        if (dbPort == null) {
            dbPort = span.getTagLongValue("net.peer.port");
        }
        String dbIp = span.getTagValue("net.sock.peer.name");
        if (StringUtils.isBlank(dbIp)) {
            dbIp = span.getTagValue("net.peer.name");
        }
        if (StringUtils.isBlank(dbIp) || dbPort == null) {
            log.info("异常redis类型span:{}", JSON.toJSONString(span));
            return null;
        }
        String namespace = span.getNamespace();
        RelationDetail relationDetail = new RelationDetail();
        String dbAddress = dbIp + ":" + dbPort;
        VertexDataModel dbServerNode = new VertexDataModel(ServiceNodeIdUtil.generateServiceId(dbAddress), dbAddress, REDIS, namespace);
        relationDetail.setEndVid(dbServerNode);

        VertexDataModel clientNode = new VertexDataModel(generateServiceNodeIdByNamespace(serviceName, namespace), serviceName, JAVA_APPLICATION, namespace);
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
    public static RelationDetail generateMqConsumerRelation(Span span, String serviceName) {
        //mq消费者
        String topic = span.getTagValue("messaging.destination.name");
        String mqSystem = span.getTagValue("messaging.system");
        RelationDetail relationDetail = new RelationDetail();
        String namespace = span.getNamespace();
        VertexDataModel topicVertex = new VertexDataModel(generateServiceNodeIdByNamespace(topic, namespace), topic, mqSystem, namespace);
        relationDetail.setStartVid(topicVertex);

        VertexDataModel consumerVertex = new VertexDataModel(generateServiceNodeIdByNamespace(serviceName, namespace), serviceName, JAVA_APPLICATION, namespace);
        relationDetail.setEndVid(consumerVertex);

        EdgeDataModel edge = new EdgeDataModel();
        edge.setStartVid(topicVertex.getId());
        edge.setEndVid(consumerVertex.getId());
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
    public static RelationDetail generateMqProducerRelation(Span span, String serviceName) {
        //mq消费者
        String topic = span.getTagValue("messaging.destination.name");
        String mqSystem = span.getTagValue("messaging.system");
        String namespace = span.getNamespace();
        RelationDetail relationDetail = new RelationDetail();

        VertexDataModel topicVertex = new VertexDataModel(generateServiceNodeIdByNamespace(topic, namespace), topic, mqSystem, namespace);
        relationDetail.setEndVid(topicVertex);

        VertexDataModel producer = new VertexDataModel(generateServiceNodeIdByNamespace(serviceName, namespace), serviceName, JAVA_APPLICATION, namespace);
        relationDetail.setStartVid(producer);

        EdgeDataModel edge = new EdgeDataModel();
        edge.setStartVid(producer.getId());
        edge.setEndVid(topicVertex.getId());
        relationDetail.setEdge(edge);
        return relationDetail;
    }

    /**
     * 构建es之间的关系
     *
     * @param span
     * @param serviceName
     * @return
     */
    public static RelationDetail generateElasticSearchRelation(Span span, String serviceName) {
        Long dbPort = span.getTagLongValue("net.sock.peer.port");
        if (dbPort == null) {
            dbPort = span.getTagLongValue("net.peer.port");
        }
        String dbIp = span.getTagValue("net.sock.peer.name");
        if (StringUtils.isBlank(dbIp)) {
            dbIp = span.getTagValue("net.peer.name");
        }
        if (StringUtils.isBlank(dbIp) || dbPort == null) {
            return null;
        }
        RelationDetail relationDetail = new RelationDetail();
        String dbAddress = dbIp + ":" + dbPort;
        String namespace = span.getNamespace();
        VertexDataModel dbServerNode = new VertexDataModel(
                ServiceNodeIdUtil.generateServiceId(dbAddress),
                dbAddress,
                ELASTICSEARCH,
                namespace
        );
        relationDetail.setEndVid(dbServerNode);

        VertexDataModel clientNode = new VertexDataModel(
                generateServiceNodeIdByNamespace(serviceName, namespace),
                serviceName,
                JAVA_APPLICATION,
                namespace);
        relationDetail.setStartVid(clientNode);

        EdgeDataModel edge = new EdgeDataModel();
        edge.setStartVid(clientNode.getId());
        edge.setEndVid(dbServerNode.getId());
        relationDetail.setEdge(edge);
        return relationDetail;
    }

    public static String generateServiceNodeIdByNamespace(String serviceName, String namespace) {
        //生产环境的java应用服务id 直接通过service_name做md5计算得到
        if ("prod".equals(namespace)) {
            return ServiceNodeIdUtil.generateServiceId(serviceName);
        } else {
            return ServiceNodeIdUtil.generateServiceId(serviceName + "::" + namespace);
        }
    }
}
