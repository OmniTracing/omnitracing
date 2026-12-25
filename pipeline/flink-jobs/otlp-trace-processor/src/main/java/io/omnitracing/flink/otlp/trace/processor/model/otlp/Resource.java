package io.omnitracing.flink.otlp.trace.processor.model.otlp;

import lombok.Data;

import java.util.List;

/**
 * @create 2024/11/28 21:05
 * @description
 */
@Data
public class Resource {

    private List<Attribute> attributes;

    public String getAttr(String key) {
        if (key == null || key.length() == 0) {
            return null;
        }
        for (Attribute attribute : this.getAttributes()) {
            if (attribute.getKey().equals(key)) {
                return attribute.getValue().getStringValue();
            }
        }
        return null;
    }
}
