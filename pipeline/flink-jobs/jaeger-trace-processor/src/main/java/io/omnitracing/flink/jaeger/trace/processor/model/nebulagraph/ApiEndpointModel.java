package io.omnitracing.flink.jaeger.trace.processor.model.nebulagraph;

import lombok.Builder;
import lombok.Data;

/**
 * @date 2026/8/11
 * @description api endpoint模型
 */
@Data
@Builder
public class ApiEndpointModel {

    /**
     * 点id
     */
    private String vid;

    /**
     * endpointId
     */
    private String endpointId;

    /**
     * 类型
     */
    private String type;

    /**
     * 服务名
     */
    private String serviceName;

    /**
     * 属性
     */
    private String attrs;

    /**
     * 命名空间
     */
    private String namespace;

    /**
     * 最后请求时间
     */
    private long lastRequestTime;
}
