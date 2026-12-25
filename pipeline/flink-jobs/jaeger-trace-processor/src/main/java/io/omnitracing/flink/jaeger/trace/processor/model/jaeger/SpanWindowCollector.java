package io.omnitracing.flink.jaeger.trace.processor.model.jaeger;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * @date 2025/3/5
 * @description span窗口聚合对象
 */
@Data
public class SpanWindowCollector {

    private List<Span> spans = new ArrayList<Span>();

}
