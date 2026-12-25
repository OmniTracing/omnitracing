package io.omnitracing.flink.jaeger.trace.processor.model.jaeger;

import lombok.Data;

/**
 * @date 2025/3/5
 * @description
 */
@Data
public class Tag {

    private String key;
    private String vStr;
    private Long vInt64;
}
