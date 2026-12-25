package io.omnitracing.flink.otlp.trace.processor.model.otlp;

import lombok.Data;
import org.apache.commons.lang3.StringUtils;

import java.util.List;

/**
 * @create 2024/11/29 10:38
 * @description
 */
@Data
public class Span {

    private String traceId;

    private String spanId;

    private String parentSpanId;

    private String name;

    private String kind;

    private String startTimeUnixNano;

    private String endTimeUnixNano;

    private List<Attribute> attributes;


    public AttributeValue getAttributeValue(String attributeName) {
        if(this.getAttributes()==null || this.getAttributes().isEmpty() || attributeName==null || attributeName.isEmpty()) {
            return null;
        }
        for (Attribute attribute : this.getAttributes()) {
            if(attributeName.equals(attribute.getKey())) {
                return attribute.getValue();
            }
        }
        return null;
    }

    public String getAttrStrValue(String attributeName) {
        AttributeValue attributeValue = this.getAttributeValue(attributeName);
        if(attributeValue == null) {
            return null;
        }
        return attributeValue.getStringValue();
    }


    public String getAttrStrValue(String attributeName,String defaultValue) {
        AttributeValue attributeValue = this.getAttributeValue(attributeName);
        if(attributeValue == null || StringUtils.isEmpty(attributeValue.getStringValue())) {
            return defaultValue;
        }
        return attributeValue.getStringValue();
    }

    public Integer getAttrIntValue(String attributeName) {
        AttributeValue attributeValue = this.getAttributeValue(attributeName);
        if(attributeValue == null) {
            return null;
        }
        return Integer.valueOf(String.valueOf(attributeValue.getIntValue()));
    }


    //判断是否是数据库类型span
    public boolean isDbSystemSpan() {
        return StringUtils.isNotBlank(this.getAttrStrValue("db.system"));
    }

    public boolean isRpcSystemSpan() {
        return StringUtils.isNotBlank(this.getAttrStrValue("rpc.system"));
    }
}
