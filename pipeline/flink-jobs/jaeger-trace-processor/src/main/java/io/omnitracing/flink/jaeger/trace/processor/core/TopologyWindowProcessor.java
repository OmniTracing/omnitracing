package io.omnitracing.flink.jaeger.trace.processor.core;

import com.google.common.cache.Cache;
import io.omnitracing.flink.jaeger.trace.processor.constants.TopologyConstants;
import io.omnitracing.flink.jaeger.trace.processor.function.adapter.impl.ApiEndpointTopologyAdaptor;
import io.omnitracing.flink.jaeger.trace.processor.function.adapter.impl.ApplicationTopologyAdaptor;
import io.omnitracing.flink.jaeger.trace.processor.model.jaeger.Span;
import io.omnitracing.flink.jaeger.trace.processor.model.nebulagraph.ApiEndpointModel;
import io.omnitracing.flink.jaeger.trace.processor.model.nebulagraph.EdgeDataModel;
import io.omnitracing.flink.jaeger.trace.processor.model.nebulagraph.VertexDataModel;
import io.omnitracing.flink.jaeger.trace.processor.model.nebulagraph.WindowApiEndpointModel;
import io.omnitracing.flink.jaeger.trace.processor.model.nebulagraph.WindowApplicationDataModel;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import static io.omnitracing.flink.jaeger.trace.processor.cache.TopologyCacheManager.API_ENDPOINT_EDGE_CACHE;
import static io.omnitracing.flink.jaeger.trace.processor.cache.TopologyCacheManager.API_ENDPOINT_VERTEX_CACHE;
import static io.omnitracing.flink.jaeger.trace.processor.cache.TopologyCacheManager.APP_EDGE_CACHE;
import static io.omnitracing.flink.jaeger.trace.processor.cache.TopologyCacheManager.APP_VERTEX_CACHE;

/**
 * Shared topology extraction and deduplication processor used by both Flink and Lite runtimes.
 */
public class TopologyWindowProcessor {

    private final ApplicationTopologyAdaptor applicationTopologyAdaptor;
    private final ApiEndpointTopologyAdaptor apiEndpointTopologyAdaptor;

    public TopologyWindowProcessor() {
        this.applicationTopologyAdaptor = new ApplicationTopologyAdaptor();
        this.apiEndpointTopologyAdaptor = new ApiEndpointTopologyAdaptor();
    }

    public static Map<String, List<Span>> groupByTraceId(Collection<Span> spans) {
        if (spans == null || spans.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<String, List<Span>> spansByTraceId = new HashMap<>();
        for (Span span : spans) {
            if (span == null || span.getTraceId() == null) {
                continue;
            }
            spansByTraceId.computeIfAbsent(span.getTraceId(), key -> new ArrayList<>()).add(span);
        }
        return spansByTraceId;
    }

    public List<WindowApplicationDataModel> processApplicationTopology(Map<String, List<Span>> spansByTraceId) {
        if (spansByTraceId == null || spansByTraceId.isEmpty()) {
            return Collections.emptyList();
        }
        long now = System.currentTimeMillis();
        List<WindowApplicationDataModel> nonEmpty = new ArrayList<>();
        for (WindowApplicationDataModel window : applicationTopologyAdaptor.convert(spansByTraceId)) {
            WindowApplicationDataModel filtered = filterApplicationWindow(window, now);
            if (filtered != null) {
                nonEmpty.add(filtered);
            }
        }
        return nonEmpty;
    }

    public List<WindowApiEndpointModel> processApiEndpointTopology(Map<String, List<Span>> spansByTraceId) {
        if (spansByTraceId == null || spansByTraceId.isEmpty()) {
            return Collections.emptyList();
        }
        long now = System.currentTimeMillis();
        List<WindowApiEndpointModel> nonEmpty = new ArrayList<>();
        for (WindowApiEndpointModel window : apiEndpointTopologyAdaptor.convert(spansByTraceId)) {
            WindowApiEndpointModel filtered = filterApiEndpointWindow(window, now);
            if (filtered != null) {
                nonEmpty.add(filtered);
            }
        }
        return nonEmpty;
    }

    private WindowApplicationDataModel filterApplicationWindow(WindowApplicationDataModel window, long now) {
        if (window == null) {
            return null;
        }
        Set<VertexDataModel> vertices = filterUnseen(
                window.getVertexDataModelSet(),
                APP_VERTEX_CACHE,
                vertex -> String.format(TopologyConstants.VERTEX_KEY, vertex.getId()),
                now
        );
        Set<EdgeDataModel> edges = filterUnseen(
                window.getEdgeDataModelSet(),
                APP_EDGE_CACHE,
                edge -> String.format(TopologyConstants.EDGE_KEY, edge.getStartVid(), edge.getEndVid()),
                now
        );
        if (vertices.isEmpty() && edges.isEmpty()) {
            return null;
        }
        WindowApplicationDataModel filtered = new WindowApplicationDataModel();
        filtered.setVertexDataModelSet(vertices);
        filtered.setEdgeDataModelSet(edges);
        return filtered;
    }

    private WindowApiEndpointModel filterApiEndpointWindow(WindowApiEndpointModel window, long now) {
        if (window == null) {
            return null;
        }
        Set<ApiEndpointModel> endpoints = filterUnseen(
                window.getApiEndpointSets(),
                API_ENDPOINT_VERTEX_CACHE,
                endpoint -> String.format(TopologyConstants.VERTEX_KEY, endpoint.getVid()),
                now
        );
        Set<EdgeDataModel> edges = filterUnseen(
                window.getEdgeDataSets(),
                API_ENDPOINT_EDGE_CACHE,
                edge -> String.format(TopologyConstants.EDGE_KEY, edge.getStartVid(), edge.getEndVid()),
                now
        );
        if (endpoints.isEmpty() && edges.isEmpty()) {
            return null;
        }
        WindowApiEndpointModel filtered = new WindowApiEndpointModel();
        filtered.setApiEndpointSets(endpoints);
        filtered.setEdgeDataSets(edges);
        return filtered;
    }

    private static <T> Set<T> filterUnseen(
            Set<T> items,
            Cache<String, Long> cache,
            Function<T, String> keyExtractor,
            long now
    ) {
        Set<T> unseen = new HashSet<>();
        if (items == null || items.isEmpty()) {
            return unseen;
        }
        for (T item : items) {
            String key = keyExtractor.apply(item);
            if (cache.getIfPresent(key) == null) {
                unseen.add(item);
                cache.put(key, now);
            }
        }
        return unseen;
    }
}
