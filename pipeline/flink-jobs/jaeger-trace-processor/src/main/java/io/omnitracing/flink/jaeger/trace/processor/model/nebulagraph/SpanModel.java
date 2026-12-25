package io.omnitracing.flink.jaeger.trace.processor.model.nebulagraph;


import lombok.Data;

/**
 * @create 2024/11/8 17:32
 * @description
 */
@Data
public class SpanModel {

    private String id;

    private long startTime;

    private int seqNo;

    private String childOf;

    //span相关的系统类型 （Kafka/MySQL/Redis/Service）
    private String systemType;

    private String name;

    private String ip;

}
