package io.omnitracing.flink.otlp.trace.processor.model.otlp;

import lombok.Data;

/**
 * @create 2024/11/29 10:35
 * @description
 */
@Data
public class AttributeValue {

    private String stringValue;

    private Object intValue;

}
