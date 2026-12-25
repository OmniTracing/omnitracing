package io.omnitracing.observation.core.storage.topology;

import io.omnitracing.observation.core.config.NebulaGraphClient;
import io.omnitracing.observation.core.model.topology.VertexDataModel;
import com.vesoft.nebula.client.graph.data.Node;
import com.vesoft.nebula.client.graph.data.ResultSet;
import com.vesoft.nebula.client.graph.data.ValueWrapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.UnsupportedEncodingException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * @date 2026/8/7
 * @description 拓扑-图存储
 */
@Service
@Slf4j
public class TopologyNebulaGraphStorage implements TopologyStorage {

    private NebulaGraphClient nebulaGraphClient;

    public TopologyNebulaGraphStorage(NebulaGraphClient nebulaGraphClient) {
        this.nebulaGraphClient = nebulaGraphClient;
    }

    @Override
    public List<VertexDataModel> queryDownstreamNodes(String serviceName, String namespace) {
        String nGQL = "MATCH (v1:service_node)-[e:call]->(v2:service_node)\n" +
                "where v1.service_node.name=='%s'  \n" +
                "and v1.service_node.namespace=='%s'\n" +
                "RETURN v2";
        nGQL = String.format(nGQL, escapeNgql(serviceName), escapeNgql(namespace));
        ResultSet resultSet = nebulaGraphClient.executeNGql(nGQL);
        return convertToVertexDataModel(resultSet);
    }

    @Override
    public List<VertexDataModel> queryUpstreamNodes(String serviceName, String namespace) {
        String nGQL = "MATCH (v1:service_node)-[e:call]->(v2:service_node)\n" +
                "where v2.service_node.name=='%s'  \n" +
                "and v2.service_node.namespace=='%s'\n" +
                "RETURN v1";
        nGQL = String.format(nGQL, escapeNgql(serviceName), escapeNgql(namespace));
        ResultSet resultSet = nebulaGraphClient.executeNGql(nGQL);
        return convertToVertexDataModel(resultSet);
    }

    private static String escapeNgql(String raw) {
        if (raw == null) {
            return "";
        }
        return raw.replace("\\", "\\\\").replace("'", "\\'").replace("\"", "\\\"");
    }

    /**
     * 点数据转换
     *
     * @param resultSet
     * @return
     * @throws UnsupportedEncodingException
     */
    private List<VertexDataModel> convertToVertexDataModel(ResultSet resultSet) {
        List<VertexDataModel> vertexDataModels = new ArrayList<>();

        for (int i = 0; i < resultSet.rowsSize(); i++) {
            ResultSet.Record record = resultSet.rowValues(i);
            // 取第一个列的数据
            ValueWrapper value = record.get(0);
            // 判断该值是否为一个点（Vertex）
            if (!value.isVertex()) {
                continue;
            }

            Node node = null;
            try {
                node = value.asNode();
                // VID解析
                ValueWrapper vidWrapper = node.getId();
                String vid = vidWrapper.isString() ? vidWrapper.asString() : String.valueOf(vidWrapper.asLong());
                // tag 列表（一个点可以有多个 tag）
                List<String> tagNames = node.tagNames();
                VertexDataModel vertexDataModel = new VertexDataModel();
                List<Map<String, String>> tags = new ArrayList<>();
                for (String tagName : tagNames) {
                    HashMap<String, ValueWrapper> props = node.properties(tagName);
                    Map<String, String> tagMap = new HashMap<>();
                    for (String propKey : props.keySet()) {
                        ValueWrapper propVal = props.get(propKey);
                        tagMap.put(propKey, parseValue(propVal).toString());
                    }
                    tags.add(tagMap);
                }
                vertexDataModel.setId(vid);
                vertexDataModel.setTags(tags);
                vertexDataModels.add(vertexDataModel);

            } catch (Exception e) {
                log.error("convertToVertexDataModel error:",e);
            }
        }
        return vertexDataModels;
    }

    /**
     * 把 ValueWrapper 转成 Java 常用类型，方便打印/落库
     */
    private static Object parseValue(ValueWrapper v) throws UnsupportedEncodingException {
        if (v == null || v.isEmpty() || v.isNull()) {
            return null;
        }
        if (v.isString()) {
            return v.asString();
        }
        if (v.isLong()) {
            return v.asLong();
        }
        if (v.isBoolean()) {
            return v.asBoolean();
        }
        if (v.isDouble()) {
            return v.asDouble();
        }
        if (v.isTime()) {
            return v.asTime();
        }
        if (v.isDate()) {
            return v.asDate();
        }
        if (v.isDateTime()) {
            return v.asDateTime();
        }
        if (v.isList()) {
            return v.asList();
        }
        if (v.isMap()) {
            return v.asMap();
        }
        return v.toString();
    }

}
