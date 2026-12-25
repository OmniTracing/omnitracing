package io.omnitracing.flink.jaeger.trace.processor.model.nebulagraph;

import com.alibaba.fastjson.JSON;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * @create 2024/11/11 14:28
 * @description
 */
@Data
@NoArgsConstructor
public class VertexDataModel {

    private String id;
    /**
     * 节点名称
     */
    private String name;

    /**
     * 节点类型
     */
    private String type;

    /**
     * 环境
     */
    private String namespace;

    /**
     * 扩展属性
     */
    private Map<String,String> attrs = new HashMap<>(1);


    @Override
    public String toString() {
        String attrStr = JSON.toJSONString(attrs);
        attrStr = attrStr.replace("\"", "\\\"");
        return "\"" + id + "\":(\"" + name + "\"," + "\"" + type + "\"," + "\"" + attrStr + "\"," + "\""+namespace+"\""+")";
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        VertexDataModel that = (VertexDataModel) o;
        return Objects.equals(id, that.id) && Objects.equals(name, that.name) && Objects.equals(type, that.type);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, name, type);
    }

    public VertexDataModel(String id, String name, String type,String namespace) {
        this.id = id;
        this.name = name;
        this.type = type;
        this.namespace = namespace;
        this.attrs = new HashMap<>(1);
    }

    public VertexDataModel(String id, String name, String type,String namespace, Map<String, String> attrs) {
        this.id = id;
        this.name = name;
        this.type = type;
        this.namespace = namespace;
        this.attrs = attrs;
    }
}
