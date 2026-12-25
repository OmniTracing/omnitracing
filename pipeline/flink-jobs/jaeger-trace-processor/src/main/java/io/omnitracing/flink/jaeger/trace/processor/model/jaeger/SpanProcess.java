package io.omnitracing.flink.jaeger.trace.processor.model.jaeger;

import lombok.Data;

import java.util.List;

/**
 * @date 2025/3/5
 * @description
 */
@Data
public class SpanProcess {

    private String serviceName;
    private List<Tag> tags;

}
