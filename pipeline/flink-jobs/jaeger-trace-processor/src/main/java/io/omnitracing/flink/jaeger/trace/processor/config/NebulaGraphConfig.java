package io.omnitracing.flink.jaeger.trace.processor.config;

import lombok.Data;

import java.io.Serializable;

/**
 * @date 2026/8/10
 * @description NebulaGraph连接配置
 */
@Data
public class NebulaGraphConfig implements Serializable {

    private String host;

    private int port;

    private String username;

    private String password;

    private String space;

    private int maxConnections = 30;

}
