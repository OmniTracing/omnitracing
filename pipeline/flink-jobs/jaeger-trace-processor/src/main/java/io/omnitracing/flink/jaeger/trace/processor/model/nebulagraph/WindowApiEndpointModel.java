package io.omnitracing.flink.jaeger.trace.processor.model.nebulagraph;

import lombok.Data;

import java.util.Set;

/**
 * @date 2026/8/11
 * @description window api endpoint模型
 */
@Data
public class WindowApiEndpointModel {

    /**
     * api endpoint模型 数据集合
     */
    private Set<ApiEndpointModel> apiEndpointSets;

    /**
     * 边数据集合
     */
    private Set<EdgeDataModel> edgeDataSets;
}
