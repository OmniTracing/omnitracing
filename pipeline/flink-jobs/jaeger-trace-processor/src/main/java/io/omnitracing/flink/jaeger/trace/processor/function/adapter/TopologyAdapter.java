package io.omnitracing.flink.jaeger.trace.processor.function.adapter;

import io.omnitracing.flink.jaeger.trace.processor.model.jaeger.Span;

import java.util.List;
import java.util.Map;

/**
 * @date 2026/8/11
 * @description 拓扑适配器
 */
public interface TopologyAdapter<T> {

    /**
     * 将每个trace的span集合转换为窗口数据
     *
     * @param spansMap
     * @return
     */
    List<T> convert(Map<String, List<Span>> spansMap);
}
